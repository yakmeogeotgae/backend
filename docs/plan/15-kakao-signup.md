# Plan: 카카오 가입

- 상태: 승인
- spec: `docs/spec/15-kakao-signup.md`

카카오는 테스트에서 가짜 HTTP 서버로 대신한다. 가입 응용 계층의 동시성 테스트(작업 6)가 `docs/testing.md`의 "동시성 테스트의 도구와 확인 환경"을 처음 정한다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 닉네임 규칙 (도메인) | AC-2, AC-3(0자, 1자, 30자, 31자), AC-4(조건마다) |
| 2 | 회원 생성: 프로필 아이콘 목록, 가입 동의 확인 (도메인) | AC-6(항목마다), AC-7 |
| 3 | `V2` 마이그레이션, 회원·소셜 계정·기기 로그인의 필드 | AC-21: 같은 회원의 소셜 계정, 같은 제공자 회원 ID의 소셜 계정을 저장하면 DB가 거절한다. 마이그레이션 확인(CI) |
| 4 | 서버 토큰 발급 (jjwt, HS256), 설정, 비밀 값 | AC-16, AC-17(만료 직전과 직후, 종류), AC-20(없음, 31바이트, 32바이트) |
| 5 | 카카오 토큰 확인 (인프라 계층): 토큰 정보 조회, 앱 ID 확인, 제한 시간 | AC-11, AC-12, AC-13(5xx, 연결 실패, 제한 시간 초과), AC-22(공백, 제어 문자, 한글: 조건마다. 카카오를 호출하지 않는다). 제한 시간은 테스트용 짧은 설정으로 확인한다 |
| 6 | 가입 (응용 계층): 확인, 회원·소셜 계정·기기 로그인 저장, 토큰 발급, 해시 저장 | AC-1, AC-5, AC-10(카카오 호출 없음, 아무것도 생기지 않음), AC-14, AC-15(동시 요청), AC-18. 동시성의 도구는 `ExecutorService`와 `CountDownLatch`, 환경은 로컬 H2와 CI PostgreSQL이다 |
| 7 | 가입 API (표현 계층), 요청 DTO의 검증, `SignUpControllerDocs`, 오류 코드 `AUTH_PROVIDER_UNAVAILABLE`·`MEMBER_ALREADY_SIGNED_UP` | AC-1(요청과 응답의 모양, 201, 경로 `/v1/members`), AC-3·AC-4·AC-6·AC-7·AC-8: 요청 단계에서 거절하고 서비스를 부르지 않으며 오류 항목에 필드와 사유가 있다. 요청의 닉네임 검증이 도메인 `Nickname`과 같은 판정을 하고, 요청의 `provider`와 `profileIcon` 검증이 도메인 목록의 모든 값을 받는다. AC-11·AC-13·AC-14의 상태와 코드는 공통 오류 처리의 테스트와 가입 응용 계층·카카오 확인의 테스트가 확인하므로 이 계층에서 반복하지 않는다(`docs/testing.md`의 "계층"). AC-9는 Validation의 기능이라 테스트하지 않는다 |
| 8 | 로그 점검과 E2E | AC-19(성공과 거절마다 로그에 토큰 원문이 없고, DB에 카카오 토큰이 없다). 가입 한 번을 요청부터 DB까지 잇는 E2E 하나(AC-1, AC-18). AC-22: 한글이 든 카카오 토큰으로 요청해도 거절하고 로그에 토큰 원문이 없다 |

## 구조
- `MemberSignUpRequest`가 입력 DTO 셋(`NewSignUpConsent`, `NewSocialAccount`, `NewMemberProfile`)을 만든다. `SignUpController` → `SignUpService.signUp`. 서비스는 `SignUpResult`(회원과 `TokenResponse`)를 돌려준다.
- `SignUpService`는 의존이 셋이고 흐름은 세 줄이다.
  1. `MemberManager.newMember`(member의 구현 계층): 값 객체(`Nickname`, `ProfileIcon`, `SignUpConsent`)를 만들어 저장하지 않은 회원을 만든다. 값이 틀리면 여기서 거절한다.
  2. `ProviderTokenVerifier.verify`: 제공자를 확인하고 카카오에 토큰을 묻는다. 트랜잭션 밖이다.
  3. `SignUpManager.signUp`(`@Transactional`): 이미 가입했는지 확인, 회원 저장, 소셜 계정 저장, 기기 로그인 시작.
- `SignUpManager`는 `MemberManager`, `SocialAccountManager`, `DeviceLoginManager`를 쓴다.
- `DeviceLoginManager.start`는 리프레시 토큰 발급, 기기 로그인 저장(해시), 액세스 토큰 발급을 하고 `TokenResponse`를 돌려준다. 액세스 토큰이 기기 로그인 ID를 담아서 `TokenIssuer` 하나로는 합치지 못한다.
- `SignUpController`는 `SignUpControllerDocs`(`@Tag`, `@Operation`)를 상속하고 Swagger 어노테이션을 달지 않는다. 요청과 응답 DTO의 필드마다 `@Schema`가 있다.
- `MemberSignUpRequest`는 도메인과 같은 규칙을 Bean Validation으로 미리 확인한다. 닉네임은 정규화한 뒤의 길이를 봐야 해서 `@NicknameFormat`(`auth.presentation.validation`)을 쓴다. 요청 DTO는 도메인을 참조하지 않으므로 규칙을 복사하고, 일관성 테스트가 도메인 `Nickname`과 같은 판정인지 확인한다.
- `SignUpService`는 가입이 성공하면 `[SignUpService] 가입 - memberId, provider`를 한 줄 남긴다. 토큰은 남기지 않는다.
- 토큰은 `TokenResponse`(액세스, 리프레시) 하나로 묶는다. 응답의 JSON 모양은 spec의 `API` 그대로다.
