# Plan: 카카오 로그인

- 상태: 승인
- spec: `docs/spec/21-kakao-login.md`

카카오는 테스트에서 가짜 HTTP 서버로 대신한다(#15). 카카오 토큰 확인의 조건(AC-7)은 #15의 `KakaoClient` 테스트가 전수로 확인하므로, 이 티켓은 확인이 실패하면 기기 로그인이 생기지 않는 것만 확인한다(`docs/testing.md`의 "계층").

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 오류 코드 `MEMBER_NOT_SIGNED_UP`, 소셜 계정으로 회원 ID 찾기 (`SocialAccountManager`, `SocialAccountRepository`) | AC-1(가입한 계정이면 그 회원의 ID), AC-3(소셜 계정이 없으면 거절, 같은 제공자의 다른 회원 ID도 거절) |
| 2 | 로그인 (응용 계층, `AuthService`): 확인, 회원 ID 찾기, 기기 로그인 시작 | AC-1(회원과 소셜 계정이 늘지 않고 기기 로그인이 하나 생김), AC-2(앞의 기기 로그인과 해시가 그대로, 두 리프레시 토큰이 다름), AC-3, AC-7(확인이 던지는 예외마다 기기 로그인이 생기지 않음), AC-8(액세스 토큰이 새 기기 로그인의 ID를 담음, 해시만 저장), AC-9(동시 요청. 도구는 `ExecutorService`와 `CountDownLatch`, 환경은 로컬 H2와 CI PostgreSQL) |
| 3 | 로그인 API (표현 계층): `AuthLoginRequest`, `LoginResponse`, `AuthController`, `AuthControllerDocs` | AC-1(요청과 응답의 모양, 200, 경로 `/v1/auth/login`), AC-4(요청 단계에서 거절하고 서비스를 부르지 않음, 오류 항목에 필드와 사유, `provider`가 도메인 목록의 모든 값을 받음), AC-6. AC-3·AC-7의 상태와 코드는 공통 오류 처리의 테스트와 작업 1·2가 확인하므로 반복하지 않는다. AC-5는 Validation의 기능이라 테스트하지 않는다 |
| 4 | 로그 점검과 E2E | AC-10(성공과 거절마다 로그에 토큰 원문이 없고 DB에 카카오 토큰이 없음). 가입에서 로그인까지 잇는 E2E 하나(AC-1, AC-2, AC-8) |

## 구조
- `AuthLoginRequest`가 입력 DTO 하나(`LoginCredential`: 제공자와 소셜 토큰)를 만든다. `AuthController` → `AuthService.login`. 서비스는 `TokenResponse`(#15)를 돌려주고, `LoginResponse`가 그것에서 만들어진다.
- 컨트롤러와 서비스는 유스케이스마다 나누지 않고 도메인 `auth`마다 하나다(`docs/conventions.md`의 "서비스와 구현 계층"). 구현 계층은 새 클래스 없이 애그리거트별 `SocialAccountManager`, `DeviceLoginManager`를 쓴다. #15의 `SignUp*`는 이 티켓이 합치지 않는다.
- `AuthService`는 의존이 셋이고 흐름은 세 줄이다. 트랜잭션을 열지 않는다. 쓰기가 기기 로그인 저장 하나라 저장소의 `save`가 연 트랜잭션이면 되고, 카카오를 기다리는 동안 트랜잭션을 열지 않는다(`docs/conventions.md`의 "서비스와 구현 계층").
  1. `ProviderTokenVerifier.verify`(#15): 제공자를 확인하고 카카오에 토큰을 묻는다.
  2. `SocialAccountManager.findMemberId`: 소셜 계정으로 회원 ID를 찾는다. 없으면 `MEMBER_NOT_SIGNED_UP`으로 거절한다.
  3. `DeviceLoginManager.start`(#15): 리프레시 토큰 발급, 기기 로그인 저장(해시), 액세스 토큰 발급을 하고 `TokenResponse`를 돌려준다.
- `AuthController`는 `AuthControllerDocs`(`@Tag`, `@Operation`)를 상속하고 Swagger 어노테이션을 달지 않는다. 요청과 응답 DTO의 필드마다 `@Schema`가 있다. 컨트롤러, Docs, 서비스의 메서드 이름은 `login`이다.
- `AuthLoginRequest`는 `provider`와 `providerToken`을 Bean Validation으로 확인한다. 규칙은 `MemberSignUpRequest`와 같다.
- `AuthService`는 로그인이 성공하면 `[AuthService] 로그인 - memberId, provider`를 한 줄 남긴다. 토큰은 남기지 않는다.
