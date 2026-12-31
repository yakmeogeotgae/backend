# Plan: Apple 가입과 로그인

- 상태: 승인
- spec: `docs/spec/19-apple-signup-login.md`

Apple은 테스트에서 공개 키의 목록을 주는 가짜 HTTP 서버로 대신한다. 테스트가 RSA 키를 만들어 그 공개 키를 가짜 서버에 올리고, 같은 키로 ID 토큰에 서명한다. ID 토큰 확인의 조건(AC-4~AC-6)은 `AppleClient`의 테스트가 전수로 확인하고, 응용 계층은 예외의 종류마다 아무것도 생기지 않는 것만 확인한다(`docs/testing.md`의 "계층").

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 구조 검사 변경 (`ArchitectureRules`): 요청 DTO의 도메인 enum 참조 허용, 외부 연동 계층(`external`)의 의존 방향. 앞서 넣은 "인프라 → 구현 계층의 인터페이스" 예외를 지움 | AC-13, AC-14, AC-15, AC-16, AC-17, AC-18. 위반 예시 코드로 실패를, 지키는 예시 코드로 통과를 확인한다(#22의 방식) |
| 2 | 소셜 로그인 연동의 의존 역전: 인터페이스 `SocialTokenClient`(구현 계층), `KakaoClient`와 `KakaoProperties`를 `auth/external/`로 옮기고 인터페이스를 구현, `ProviderTokenVerifier`가 제공자별로 고름 | AC-12(클라이언트가 없는 제공자가 있으면 시작 실패, 같은 제공자의 클라이언트가 둘이어도 시작 실패), 제공자마다 그 제공자의 클라이언트로 확인함. 카카오의 기존 테스트가 그대로 통과함 |
| 3 | 제공자 `APPLE` (`SocialProvider`) | 작업 2의 검사로 `AppleClient`가 없으면 시작하지 못함을 확인한다 |
| 4 | Apple ID 토큰 확인 (`auth/external/`의 `AppleClient`, `AppleProperties`), 가짜 서버 `FakeAppleServer` | AC-1(확인되면 `sub`를 돌려줌), AC-4(조건마다 401), AC-5(만료 직전에 받고 직후에 거절), AC-6(시간 초과, 연결 실패, 오류 상태, 읽지 못하는 키 목록마다 503), AC-7(예외 메시지와 로그에 ID 토큰의 원문이 없음), AC-8(설정이 없거나 비면 시작 실패) |
| 5 | enum 입력: 요청 DTO(`MemberSignUpRequest`, `AuthLoginRequest`, `MemberUpdateRequest`)와 입력 DTO(`NewSocialAccount`, `LoginCredential`, `NewMemberProfile`, `UpdateMemberProfile`)가 `SocialProvider`, `ProfileIcon`을 가짐. `MemberManager`와 `ProviderTokenVerifier`가 enum을 받음. 쓰지 않게 된 `SocialProvider.from`, `ProfileIcon.from`과 `@Pattern`을 지움 | 표현 계층 테스트: AC-9(조건마다 400과 `provider` 필드, 서비스를 부르지 않음, 받는 값이 enum의 상수 전부), AC-10(가입과 프로필 변경마다 400과 `profileIcon` 필드, 서비스를 부르지 않음), AC-11(enum 필드와 다른 필드가 함께 틀리면 enum 필드 하나만 있음) |
| 6 | enum 변환 실패의 오류 응답 (`GlobalExceptionHandler`) | AC-9, AC-10의 응답 모양(400, `DEFAULT_VALIDATION_FAILED`, 필드 이름과 사유). 로그에 요청이 보낸 값이 없음. enum이 아닌 깨진 본문은 지금처럼 `DEFAULT_MALFORMED_REQUEST`임 |
| 7 | 마이그레이션 `V4`와 소셜 계정의 제공자 회원 ID 길이 (`SocialAccount`) | 데이터 변경(255자의 제공자 회원 ID가 저장됨. CI의 PostgreSQL은 마이그레이션 확인이 스키마를 검증함) |
| 8 | Apple 가입과 로그인 (응용 계층, `MemberService`, `AuthService`) | AC-1(회원, 소셜 계정, 리프레시 토큰이 하나씩 생기고 제공자가 `APPLE`), AC-2(같은 회원으로 로그인, 리프레시 토큰 하나 생김), AC-3(카카오 회원이 있어도 Apple 가입은 새 회원, 카카오 회원과 소셜 계정은 그대로), AC-4·AC-6(401과 503마다 가입은 아무것도 생기지 않고 로그인은 리프레시 토큰이 생기지 않음) |
| 9 | API 문서와 설정: `@Schema`의 설명과 예시, `XxxControllerDocs`의 설명, 테스트 설정, CI의 `APPLE_CLIENT_IDS` | 문서 검사와 구조 검사가 통과함 |
| 10 | 로그 점검과 E2E | AC-7(가입과 로그인의 성공과 거절마다 로그에 토큰 원문이 없고 DB에 ID 토큰이 없음). Apple 가입에서 Apple 로그인까지 잇는 E2E 하나(AC-1, AC-2). 카카오와 Apple로 각각 가입하고 각각 로그인하는 E2E 하나(AC-3) |

## 구조
- 서비스의 흐름은 바뀌지 않는다. `MemberService.signUp`과 `AuthService.login`은 지금처럼 `ProviderTokenVerifier.verify`를 부르고, 트랜잭션을 새로 열지 않는다. 소셜 로그인 서버를 기다리는 동안 트랜잭션이 없다.
- `SocialTokenClient`(구현 계층, 새 인터페이스)는 `SocialProvider provider()`와 `String verify(String providerToken)`를 가진다. `verify`는 제공자 회원 ID를 돌려주고, 확인 실패는 `DEFAULT_UNAUTHENTICATED`, 제공자의 장애는 `AUTH_PROVIDER_UNAVAILABLE`로 던진다.
- `KakaoClient`와 `AppleClient`(외부 연동 계층, `auth/external/`)가 `SocialTokenClient`를 구현한다. 외부 연동 계층이 구현 계층에서 참조하는 것은 이 인터페이스뿐이고, 다른 계층은 외부 연동 계층을 참조하지 않는다(ADR-0010). `auth/infrastructure/`에는 저장소만 남는다.
- `ProviderTokenVerifier`(구현 계층)는 `List<SocialTokenClient>`를 주입받아 생성자에서 제공자별 `EnumMap`을 만든다. 클라이언트가 없거나 둘인 제공자가 있으면 생성자가 표준 예외를 던져 앱이 시작하지 못한다. `verify(SocialProvider, String)`는 제공자의 클라이언트로 확인하고 `SocialIdentity`를 돌려준다. switch가 없다.
- `AppleClient`는 공개 키의 목록을 조회하고, jjwt로 서명, 발급자, 대상, 만료를 확인하고, `sub`를 돌려준다. 새 의존 라이브러리는 없다.
- `AppleProperties`(외부 연동 계층, 새 클래스)는 `KakaoProperties`와 같은 모양이다. 앱 ID의 목록(`clientIds`, 비면 시작 실패), 기본 URL(기본값 `https://appleid.apple.com`), 시간 제한(기본값 3초)을 가진다.
- 입력 DTO는 문자열 대신 enum을 가진다. 묶음(가입 동의, 소셜 계정, 회원 정보 / 로그인 자격 / 변경할 프로필)은 그대로다. 응답 DTO는 바뀌지 않는다.
- `GlobalExceptionHandler`는 요청 본문을 읽지 못한 원인이 enum 변환의 실패이면, 실패한 필드의 이름과 사유 하나로 `DEFAULT_VALIDATION_FAILED`를 응답한다. 그 밖의 읽기 실패는 지금처럼 응답한다.
