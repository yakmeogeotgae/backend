# Spec: Apple 가입과 로그인

- 상태: 승인
- 관련: ADR-0009, ADR-0010, `docs/domain/auth.md` R-AUTH-1, `docs/domain/member.md` R-MEMBER-3, `docs/spec/15-kakao-signup.md`, `docs/spec/18-profile-change.md`, `docs/spec/21-kakao-login.md`, `docs/spec/22-code-style.md`, `policy/member.md` MEM-1 로그인 수단, MEM-2 계정과 회원, MEM-11 프로필 이미지, MEM-12 이메일

## 목표
Apple 계정으로 가입하고 다시 로그인한다. 같은 사람이 카카오와 Apple로 각각 가입하면 서로 다른 회원이다. 소셜 로그인의 제공자를 더할 때 구현 계층을 고치지 않는다.

## 범위
- 할 것:
  - Apple ID 토큰 확인: 앱이 Apple에서 받은 ID 토큰(JWT)의 서명을 Apple의 공개 키로 확인하고, 발급자, 대상, 만료를 확인한다 (티켓 담당자의 결정)
  - 가입 API와 로그인 API의 제공자에 `APPLE` 추가
  - 소셜 로그인 연동의 의존 역전: 구현 계층의 인터페이스를 `auth`의 외부 연동 계층에 둔 카카오와 Apple의 클라이언트가 구현한다 (ADR-0010)
  - 요청 DTO가 `provider`와 `profileIcon`을 도메인의 enum으로 받는다. 가입, 로그인, 프로필 변경의 요청이다 (티켓 담당자의 결정)
  - enum 필드에 상수가 아닌 값이 온 요청의 오류 응답
  - 구조 검사의 변경: 요청 DTO의 도메인 enum 참조, 외부 연동 계층의 의존 방향
  - 설정: 환경 변수 `APPLE_CLIENT_IDS`(ID 토큰의 대상으로 받을 앱 ID의 목록)
  - 소셜 계정의 제공자 회원 ID를 255자까지 저장 (티켓 담당자의 결정)
- 안 할 것:
  - Apple의 인가 코드 교환과 Apple 리프레시 토큰의 저장
  - ID 토큰의 nonce 확인 (티켓 담당자의 결정)
  - 탈퇴할 때 Apple 토큰의 해지 (#20)
  - Apple의 이메일과 이름 (MEM-12)
  - 카카오 계정과 Apple 계정의 연결 (MEM-2)
  - 푸시(FCM) 연동의 의존 역전. 푸시를 처음 만드는 티켓이 ADR-0010을 따른다
- 먼저 필요: #15, #18, #21

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를 따른다. "거절"의 오류 코드는 표에 적은 코드다. 제공자와 관계없는 가입과 로그인의 규칙(요청 값의 검사, 중복 가입, 가입하지 않은 계정, 서버 토큰의 발급, 동시 요청)은 `docs/spec/15-kakao-signup.md`와 `docs/spec/21-kakao-login.md`를 따른다.

### Apple 가입과 로그인
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | `provider`가 `APPLE`이고, ID 토큰이 확인되고, 그 Apple 계정으로 가입한 회원이 없고, 요청의 값이 모두 규칙에 맞는다 | 회원, 소셜 계정, 리프레시 토큰이 하나씩 생긴다. 소셜 계정의 제공자는 `APPLE`이고 제공자 회원 ID는 ID 토큰의 `sub`다. 응답은 #15의 AC-1과 같다 |
| AC-2 | `provider`가 `APPLE`이고, ID 토큰이 확인되고, 그 Apple 계정으로 가입한 회원이 있다 | 그 회원으로 로그인한다. 리프레시 토큰이 하나 생긴다. 응답은 #21의 AC-1과 같다 |
| AC-3 | 카카오로 가입한 사람이 Apple로 가입한다 | 새 회원이 생긴다. 카카오 회원과 그 소셜 계정은 바뀌지 않는다. 그 뒤 Apple 로그인은 Apple로 가입한 회원으로, 카카오 로그인은 카카오로 가입한 회원으로 들어간다 (MEM-2) |
| AC-4 | ID 토큰의 확인이 실패한다. 조건은 아래와 같고, 조건마다 거절한다. JWT가 아니다 / 서명을 Apple 공개 키 목록의 키로 확인하지 못한다(다른 키로 서명함, 서명이 바뀜, 목록에 없는 키 ID, 서명이 없음) / 발급자(`iss`)가 `https://appleid.apple.com`이 아니다 / 대상(`aud`)이 `APPLE_CLIENT_IDS`에 없다 / 만료됐다 / `sub`가 없다 | 401 `DEFAULT_UNAUTHENTICATED`로 거절한다. 가입은 회원, 소셜 계정, 리프레시 토큰이 생기지 않는다. 로그인은 리프레시 토큰이 생기지 않는다 |
| AC-5 | ID 토큰의 만료 시각(`exp`) 직전과 직후 | 직전에는 받고, 직후에는 AC-4와 같이 거절한다 |
| AC-6 | Apple의 공개 키 조회가 실패한다. Apple이 3초 안에 답하지 않는다 / 연결하지 못한다 / 오류로 답한다 / 키 목록을 읽지 못한다. 3초는 #15의 카카오와 같은 AI의 제안이다 | 503 `AUTH_PROVIDER_UNAVAILABLE`로 거절한다. AC-4와 같이 아무것도 생기지 않는다 |
| AC-7 | Apple 가입과 로그인의 성공과 모든 거절 | ID 토큰은 DB에 저장하지 않는다. ID 토큰과 서버 토큰의 원문이 로그에 없다 |
| AC-8 | `APPLE_CLIENT_IDS`가 없거나 비었다 | 앱이 시작하지 못한다 |

ID 토큰의 서명 알고리즘은 RS256이고, 공개 키의 목록은 `https://appleid.apple.com/auth/keys`에 있다(Apple의 Sign in with Apple REST API 문서). 서버는 ID 토큰을 확인할 때마다 공개 키의 목록을 조회한다(AI의 제안).

### 제공자와 enum 입력
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-9 | 가입과 로그인의 `provider`가 `KAKAO`도 `APPLE`도 아니다. 소문자(`kakao`)도 같다 | 400 `DEFAULT_VALIDATION_FAILED`로 거절한다. `error.data`에 `field`가 `provider`인 항목과 사유가 있다. 소셜 로그인 서버를 호출하지 않는다 |
| AC-10 | 가입과 프로필 변경의 `profileIcon`이 준비된 아이콘의 코드가 아니다 | 400 `DEFAULT_VALIDATION_FAILED`로 거절한다. `field`는 `profileIcon`이다. 회원은 생기지 않고 바뀌지 않는다 |
| AC-11 | enum 필드(`provider`, `profileIcon`)의 값이 상수가 아니고, 다른 필드도 규칙에 맞지 않는다 | `error.data`에는 enum 필드의 항목 하나만 있다. 다른 필드의 검사 결과는 없다 |
| AC-12 | 소셜 로그인의 제공자 중 클라이언트가 없는 제공자가 있다 | 앱이 시작하지 못한다 |

AC-11은 서버가 enum 필드를 읽지 못하면 요청 본문의 검증을 실행하지 않아서 생긴다. 지금까지는 틀린 필드를 모두 알렸다.

### 구조 검사
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-13 | 요청 DTO가 도메인 계층의 enum을 참조한다 | 구조 검사를 통과한다 |
| AC-14 | 요청 DTO가 도메인 계층의 enum이 아닌 클래스를 참조한다 | 구조 검사가 실패한다 (#22의 AC-4) |
| AC-15 | 외부 연동 계층의 클래스가 구현 계층의 인터페이스를 구현하고 도메인 계층을 참조한다 | 구조 검사를 통과한다 |
| AC-16 | 외부 연동 계층의 클래스가 구현 계층의 인터페이스가 아닌 클래스, 표현 계층, 응용 계층, 인프라 계층을 참조한다. 조건마다 실패한다 | 구조 검사가 실패한다 |
| AC-17 | 표현 계층, 응용 계층, 구현 계층, 인프라 계층의 클래스가 외부 연동 계층을 참조한다. 조건마다 실패한다 | 구조 검사가 실패한다 |
| AC-18 | 인프라 계층의 클래스가 구현 계층을 참조한다 | 구조 검사가 실패한다 |

## API
가입 API(`POST /v1/members`), 로그인 API(`POST /v1/auth/login`), 프로필 변경 API(`PATCH /v1/members/me`)의 경로, 요청, 응답의 모양은 #15, #18, #21과 같다. 바뀌는 것은 아래 필드다.

| 필드 | 바뀌는 것 |
|---|---|
| `provider` | `KAKAO`와 `APPLE`을 받는다. API 문서에 받는 값의 목록이 나온다 |
| `providerToken` | 카카오는 카카오 액세스 토큰, Apple은 Apple ID 토큰이다 |
| `profileIcon` | 받는 값은 그대로다(`ICON_1`~`ICON_3`). API 문서에 받는 값의 목록이 나온다 |

Apple 가입의 요청:

```json
{
  "provider": "APPLE",
  "providerToken": "Apple ID 토큰",
  "nickname": "콩이 누나",
  "profileIcon": "ICON_1",
  "termsAgreed": true,
  "privacyAgreed": true,
  "ageConfirmed": true
}
```

Apple 로그인의 요청:

```json
{
  "provider": "APPLE",
  "providerToken": "Apple ID 토큰"
}
```

enum 필드에 상수가 아닌 값이 온 응답 (400):

```json
{
  "result": "ERROR",
  "data": null,
  "error": {
    "status": 400,
    "code": "DEFAULT_VALIDATION_FAILED",
    "message": "...",
    "data": [
      {
        "field": "provider",
        "reason": "허용하지 않는 값입니다."
      }
    ]
  }
}
```

사유의 문구는 AI의 제안이다. 새 오류 코드는 없다.

## 데이터 변경
마이그레이션 `V4`로 `social_account.provider_member_id`를 VARCHAR(50)에서 VARCHAR(255)로 늘린다. Apple은 `sub`의 최대 길이를 공개하지 않는다. 255는 티켓 담당자의 결정이다.

## 정해야 할 것
- `APPLE_CLIENT_IDS`의 값: iOS 앱의 번들 ID와 Android에서 쓰는 Services ID다. Apple 개발자 계정의 설정이다. 담당자가 정한다
- 로그인과 가입 요청의 횟수 제한: 정하지 않았다
