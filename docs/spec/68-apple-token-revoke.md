# Spec: 탈퇴할 때 Apple 토큰 해지

- 상태: 승인
- 관련: ADR-0010, `docs/domain/auth.md` R-AUTH-3, `docs/spec/19-apple-signup-login.md`, `docs/spec/20-member-withdrawal.md`, `policy/member.md` MEM-1 로그인 수단, MEM-14 회원 탈퇴

## 목표
Apple로 가입한 회원이 탈퇴하면 서버가 그 회원의 Apple 토큰을 해지해, Apple 계정에 이 앱의 연결이 남지 않게 한다. App Store가 요구하고, 해지하지 못해도 탈퇴는 끝나야 한다(Apple TN3194).

## 범위
- 할 것:
  - 탈퇴 요청이 인가 코드와 ID 토큰을 받는다. 두 값은 선택 항목이다 (티켓 담당자의 결정)
  - ID 토큰을 #19와 같이 확인하고, ID 토큰의 대상(`aud`)을 앱 ID로 써서 인가 코드를 Apple 토큰으로 교환한다 (티켓 담당자의 결정)
  - 교환으로 받은 Apple 리프레시 토큰의 해지
  - ID 토큰의 Apple 회원 ID(`sub`)가 탈퇴하는 회원의 것과 다르면 해지하지 않는다 (티켓 담당자의 결정)
  - 해지를 못 해도 탈퇴는 그대로 하고 경고 로그를 남긴다 (티켓 담당자의 결정)
  - 설정: 환경 변수 `APPLE_TEAM_ID`, `APPLE_KEY_ID`, `APPLE_PRIVATE_KEY`
  - 구조 검사의 변경: 외부 연동 계층이 구현 계층의 record를 참조할 수 있다 (ADR-0010, 티켓 담당자의 결정)
- 안 할 것:
  - 가입과 로그인 때 Apple 토큰의 저장 (티켓 담당자의 결정). 해지에 쓸 토큰은 탈퇴할 때만 얻는다
  - Android의 Apple 웹 로그인(Services ID와 `redirect_uri`)으로 받은 인가 코드의 교환 (티켓 담당자의 결정). 그 코드는 교환이 실패하므로 해지하지 않고 탈퇴한다. Android의 방식이 정해지면 티켓을 따로 만든다
  - 해지하지 못한 회원의 해지를 나중에 다시 시도하는 것. 그 회원의 Apple 계정에는 앱 연결이 남고, 회원이 Apple 설정에서 직접 끊는다
  - Apple의 서버 알림(`consent-revoked`)의 처리
  - Apple의 호출을 탈퇴 응답과 따로 하는 것. 탈퇴 응답은 Apple의 세 호출(공개 키, 교환, 해지)을 기다리고, 가장 오래 걸리면 9초(호출마다 3초)를 더 기다린다
  - ID 토큰의 nonce 확인 (#19와 같다)
  - 인가 코드와 ID 토큰 중 하나만 받은 경우를 따로 거절하는 것. 둘 다 받지 않은 것과 같이 해지하지 않는다
- 먼저 필요: #19, #20 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. 탈퇴가 바꾸는 회원, 소셜 계정, 리프레시 토큰의 상태는 20:AC-1~AC-4와 같다. 아래 "탈퇴한다"는 그 상태가 되고 200으로 답한다는 뜻이다.

### 해지
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | Apple 회원이 확인되는 ID 토큰과 인가 코드로 탈퇴한다. ID 토큰의 `sub`가 그 회원의 Apple 회원 ID와 같다 | 탈퇴한다. 서버는 ID 토큰의 대상을 앱 ID로 써서 인가 코드를 Apple 토큰으로 교환하고, 받은 Apple 리프레시 토큰을 해지한다. ID 토큰의 대상이 `APPLE_CLIENT_IDS`의 둘 중 어느 것이어도 그 앱 ID로 교환하고 해지한다 |
| AC-2 | AC-1의 교환과 해지 요청 | 두 요청 모두 클라이언트 시크릿을 담는다. 클라이언트 시크릿은 `APPLE_PRIVATE_KEY`로 ES256 서명한 JWT다. 헤더의 `kid`는 `APPLE_KEY_ID`, `iss`는 `APPLE_TEAM_ID`, `sub`는 교환에 쓴 앱 ID, `aud`는 `https://appleid.apple.com`이고, `iat`와 `exp`가 있다. `exp`는 `iat`에서 6개월(Apple의 최대) 안이다 |
| AC-3 | Apple 회원이 아래처럼 해지할 값 없이 탈퇴한다. 요청 본문이 없다 / 인가 코드가 없다 / ID 토큰이 없다 / 둘 중 하나가 빈 문자열이다 | 탈퇴한다. Apple을 부르지 않는다. 해지하지 않은 것을 회원 id와 함께 경고 로그로 남긴다 |
| AC-4 | Apple 회원의 탈퇴에서 아래처럼 해지가 실패한다. ID 토큰이 19:AC-4의 조건으로 확인되지 않는다 / Apple의 공개 키 조회가 19:AC-6의 조건으로 실패한다 / Apple이 교환을 오류로 답한다(만료된 코드, 이미 쓴 코드 등) / 교환이 3초 안에 답하지 않는다 / 교환에 연결하지 못한다 / 교환의 응답에 Apple 리프레시 토큰이 없거나 응답을 읽지 못한다 / Apple이 해지를 오류로 답한다 / 해지가 3초 안에 답하지 않는다 / 해지에 연결하지 못한다. 3초는 19:AC-6과 같다 | 탈퇴한다. 해지하지 못한 것을 회원 id와 함께 경고 로그로 남긴다. 교환이 실패하면 해지를 요청하지 않는다 |
| AC-5 | Apple 회원이 다른 Apple 계정의 ID 토큰과 인가 코드로 탈퇴한다. ID 토큰은 확인되고 `sub`가 그 회원의 Apple 회원 ID와 다르다 | 탈퇴한다. 교환과 해지를 요청하지 않는다. 해지하지 않은 것을 회원 id와 함께 경고 로그로 남긴다 |
| AC-6 | 카카오 회원이 인가 코드와 ID 토큰을 담아 탈퇴한다 | 탈퇴한다. Apple을 부르지 않는다 |
| AC-7 | 탈퇴한 Apple 회원이 탈퇴하기 전에 발급한 액세스 토큰과 인가 코드, ID 토큰으로 다시 탈퇴를 요청한다 | 404 `DEFAULT_NOT_FOUND`로 거절한다 (20:AC-5). Apple을 부르지 않는다 |
| AC-8 | AC-1~AC-5의 탈퇴 | 인가 코드, ID 토큰, Apple의 토큰, 클라이언트 시크릿, `APPLE_PRIVATE_KEY`의 원문이 로그와 DB에 없다 |

### 설정
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-9 | `APPLE_TEAM_ID`, `APPLE_KEY_ID`, `APPLE_PRIVATE_KEY` 중 하나가 없거나 비었다 / `APPLE_PRIVATE_KEY`를 P-256 EC 개인 키로 읽지 못한다(다른 곡선의 EC 키 포함). 클라이언트 시크릿의 ES256이 P-256 키만 쓴다 | 앱이 시작하지 못한다 |
| AC-10 | `APPLE_PRIVATE_KEY`가 Apple에서 받은 `.p8` 파일의 내용이다 | 개인 키로 읽는다. 줄바꿈이 있어도 없어도 같다 |

### 구조 검사
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-11 | 외부 연동 계층이 구현 계층의 인터페이스가 주고받는 record를 참조한다 / 인터페이스와 record가 아닌 구현 계층의 클래스를 참조한다 | 앞의 것은 구조 검사가 통과하고, 뒤의 것은 실패한다 |

## API
요청 헤더에 액세스 토큰이 필요하다.

```
Authorization: Bearer 액세스 토큰
```

### 회원 탈퇴
`DELETE /v1/members/me`

요청 본문은 선택이다. 앱은 Apple 회원이 탈퇴할 때 Apple 로그인을 한 번 더 해서 받은 두 값을 담는다. 카카오 회원은 본문을 보내지 않는다.

```json
{
  "authorizationCode": "c1a2b3...apple-code",
  "identityToken": "eyJraWQi...apple-id-token"
}
```

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| `authorizationCode` | string | 아니오 | Apple 로그인이 준 인가 코드. 5분 안에 한 번만 쓸 수 있다(Apple) |
| `identityToken` | string | 아니오 | 같은 Apple 로그인이 준 ID 토큰 |

응답 (200)은 20의 "회원 탈퇴"와 같다. 해지의 성공과 실패는 응답에 드러나지 않는다.

```json
{
  "result": "SUCCESS",
  "data": null,
  "error": null
}
```

### 오류 코드
새 오류 코드가 없다.

## 데이터 변경
DB는 바뀌지 않는다.

설정에 환경 변수 셋을 더한다. 운영의 값은 Apple 개발자 계정의 Sign in with Apple 키에서 받는다.

| 환경 변수 | 값 |
|---|---|
| `APPLE_TEAM_ID` | 10자리 Team ID |
| `APPLE_KEY_ID` | 10자리 Key ID |
| `APPLE_PRIVATE_KEY` | 키의 `.p8` 파일 내용 |

## 정해야 할 것
없음.
