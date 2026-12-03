# Plan: 로그인 인증과 내 정보 보기

- 상태: 승인
- spec: `docs/spec/16-auth-my-info.md`

토큰의 만료는 고정한 `Clock`으로 확인하고 `sleep`을 쓰지 않는다. 같은 규칙은 가장 낮은 계층에서 전수로 확인하고, 위 계층은 연결만 확인한다(`docs/testing.md`의 "계층").

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | Spring Security 의존성. 서명 키를 `JwtProperties`가 만들고 `TokenIssuer`가 그것을 쓰게 바꾼다 | 기존 토큰 발급 테스트(15:AC-16, 15:AC-17)가 그대로 통과한다 |
| 2 | 액세스 토큰 확인 (구현 계층): 서명, 만료, 종류, 회원 ID | AC-4(조건마다), AC-5(직전, 정각, 직후), AC-6, AC-9(거절 사유에 토큰 원문이 없다) |
| 3 | 내 정보 조회 (member의 구현·응용 계층) | AC-1, AC-7(없는 회원, 삭제된 회원) |
| 4 | 인증 필터, 보안 설정, 401 응답 (auth의 표현 계층): 헤더 읽기, 공개 경로, 공통 오류 응답 | AC-2, AC-3(조건마다), AC-8(토큰 없음, 유효하지 않은 토큰). 토큰 확인의 판정은 반복하지 않고, 확인이 실패하면 401이 되는 연결을 대표 하나로 확인한다. 기존 가입 테스트와 API 문서 테스트(10:AC-18)가 그대로 통과한다 |
| 5 | 내 정보 API (member의 표현 계층): `MemberController`, `MemberControllerDocs`, `MemberResponse`. `@AuthMember`와 리졸버(`shared`) | AC-1(경로, 응답의 모양, 리졸버가 인증한 회원의 ID를 컨트롤러에 넘긴다) |
| 6 | 로그 점검과 E2E | AC-9(성공과 거절마다 로그에 토큰 원문이 없다). 가입으로 받은 토큰으로 내 정보를 조회하는 E2E 하나(AC-1) |

## 구조
- `GET /v1/members/me`: `MemberController` → `MemberService.findMember` → `MemberReader.find`. 서비스는 의존이 하나이고, 회원 엔티티를 돌려준다. `MemberController`가 `MemberResponse.from`으로 응답을 만든다. 컨트롤러는 인증한 회원의 ID를 `@AuthMember Long memberId`로 받는다.
- `@AuthMember`와 `AuthMemberArgumentResolver`는 `shared`에 둔다. 리졸버는 `SecurityContext`의 인증 정보에서 회원 ID(`Long`)를 꺼내고, 없으면 `DEFAULT_UNAUTHENTICATED`로 던진다. `shared/config/WebConfig`가 등록해서 표현 계층 테스트에도 적용된다. `auth` 클래스를 참조하지 않는다.
- `MemberReader.find`(member의 구현 계층)는 회원이 없거나 삭제됐으면 `DEFAULT_NOT_FOUND`로 던진다. 읽기 전용이라 트랜잭션을 열지 않는다.
- `AccessTokenVerifier.verify`(auth의 구현 계층): 토큰을 확인하고 회원 ID를 돌려준다. 모든 실패는 `DEFAULT_UNAUTHENTICATED`의 `CustomException`이고, 예외의 메시지와 원인에 토큰을 담지 않는다. 서명 키는 `JwtProperties`에서 받고, 만료는 `Clock`으로 판단한다. 리포지토리를 쓰지 않는다(ADR-0009).
- `auth.presentation.security` 패키지: `AccessTokenAuthenticationFilter`, `SecurityConfig`, `JsonAuthenticationEntryPoint`. `AccessTokenVerifier`를 쓰므로 `shared`가 아닌 `auth`에 둔다(`shared`가 `auth`를 참조하면 순환이 생긴다).
  - 필터는 모든 요청이 거치고 응답을 쓰지 않는다. 헤더의 토큰이 유효하면 회원 ID를 인증 정보로 두고, 토큰이 없거나 유효하지 않으면 인증 정보를 두지 않고 다음으로 넘긴다. 실패의 사유는 토큰 없이 로그에 남긴다.
  - `SecurityConfig`가 경로를 막는다. 공개 경로는 `permitAll`, 나머지는 `authenticated`다. 세션은 쓰지 않고 CSRF, 폼 로그인, HTTP Basic은 끈다. 필터는 `UsernamePasswordAuthenticationFilter` 앞에 넣는다.
  - `JsonAuthenticationEntryPoint`가 인증이 필요한 경로의 401을 `ApiResponse` 오류로 쓴다. 401을 쓰는 곳은 여기 하나다.
- 공개 경로는 `POST /v1/members`, `POST /v1/auth/login`(#21)과 API 문서의 경로(`/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`, `/webjars/**`)다. 나머지는 인증을 요구한다. 서버에 없는 경로도 토큰이 없으면 401이다. 로그인한 회원이면 다르게 보이는 공개 API는 아직 없어서 `@AuthMember`에 선택 옵션을 두지 않는다.
