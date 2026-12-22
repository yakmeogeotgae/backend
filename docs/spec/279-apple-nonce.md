# Spec: Apple ID 토큰의 nonce 확인

- 상태: 승인
- 관련: ADR-0010, `docs/domain/auth.md`, `docs/spec/15-kakao-signup.md`, `docs/spec/19-apple-signup-login.md`, `docs/spec/21-kakao-login.md`, `docs/spec/68-apple-token-revoke.md`, `policy/member.md` MEM-1 로그인 수단

## 목표
새어 나간 Apple ID 토큰만으로는 그 회원으로 가입하거나 로그인할 수 없다. 지금은 만료 전의 ID 토큰을 누가 보내도 받는다. Apple은 서버가 ID 토큰의 nonce도 확인해야 한다고 안내한다(Apple의 Verifying a user).

앱은 Apple 로그인마다 nonce를 만들어 그 해시를 Apple에 보내고, 원래 값을 ID 토큰과 함께 서버에 보낸다. ID 토큰에는 해시만 있어서, ID 토큰만 가진 사람은 원래 값을 모른다. Firebase가 안내하는 방식과 같다.

## 범위
- 할 것:
  - 가입과 로그인의 요청이 nonce를 받고, 제공자가 Apple이면 ID 토큰의 `nonce`와 비교한다
  - nonce가 없는 Apple 요청과 nonce가 맞지 않는 Apple 요청의 거절 (담당자 결정)
- 안 할 것:
  - 같은 ID 토큰과 nonce를 다시 보낸 요청의 거절 (담당자 결정). ID 토큰과 nonce가 함께 새어 나가면, 만료 전까지는 다른 사람이 그 회원으로 로그인할 수 있다
  - 탈퇴할 때 받는 ID 토큰의 nonce 확인 (담당자 결정). 탈퇴는 액세스 토큰으로 본인을 확인하고, ID 토큰은 Apple 토큰을 해지하는 데만 쓴다
  - nonce를 보내지 않는 앱을 받아 주는 기간. 출시 전이라 쓰는 사람이 없다. 이 변경을 병합한 뒤 앱이 nonce를 보낼 때까지(yakmeogeotgae/app#171) iOS 앱은 Apple로 가입하거나 로그인하지 못한다
  - ID 토큰의 `nonce_supported` 확인. Apple은 이 값이 `false`이면 nonce를 선택으로 다뤄도 된다고 안내한다. 이 서버는 이 값을 보지 않고, `nonce`가 없는 ID 토큰을 AC-3으로 거절한다
  - nonce의 길이와 문자의 검사. 앱이 짧거나 늘 같은 값을 보내도 해시가 맞으면 받는다
  - nonce가 없고 다른 필드도 규칙에 맞지 않는 요청에서 둘을 한 번에 알리는 것. 다른 필드를 먼저 알리고, nonce는 그 필드를 고친 다음 요청에서 알린다
- 먼저 필요: #19, #68 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를 따른다. nonce 밖의 확인은 19:AC-1~AC-7과 같다. "맞는 nonce"는 UTF-8 바이트의 SHA-256 해시를 소문자 16진수 64자로 적은 값이 ID 토큰의 `nonce`와 같은 값이다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | `provider`가 `APPLE`이고, 맞는 nonce와 19:AC-4의 확인을 모두 통과하는 ID 토큰으로 가입하거나 로그인한다 | 가입은 19:AC-1, 로그인은 19:AC-2와 같다 |
| AC-2 | `provider`가 `APPLE`이고 nonce가 없다. 보내지 않음 / `null` / 빈 문자열 / 공백뿐 | 400 `DEFAULT_VALIDATION_FAILED`로 거절한다. `error.data`에 `field`가 `nonce`인 항목과 사유가 있다. Apple을 부르지 않는다. 가입은 회원, 소셜 계정, 리프레시 토큰이 생기지 않고, 로그인은 리프레시 토큰이 생기지 않는다 |
| AC-3 | `provider`가 `APPLE`이고 nonce가 맞지 않는다. 다른 nonce다 / ID 토큰의 `nonce`에 있는 해시를 그대로 보냈다 / ID 토큰에 `nonce`가 없다 | 401 `DEFAULT_UNAUTHENTICATED`로 거절한다. AC-2와 같이 아무것도 생기지 않는다 |
| AC-4 | Apple 로그인이 `MEMBER_NOT_SIGNED_UP`으로 끝난 뒤, 만료 전에 같은 ID 토큰과 nonce로 가입한다 | 가입한다 |
| AC-5 | `provider`가 `KAKAO`이고 nonce를 함께 보낸다 | nonce를 보내지 않은 요청과 같다 (담당자 결정) |
| AC-6 | Apple 회원이 `nonce`가 있는 ID 토큰과 인가 코드로 탈퇴한다 | 68:AC-1과 같이 해지한다 |
| AC-7 | Apple 가입과 로그인의 성공과 모든 거절 | nonce의 원문이 로그와 DB에 없다 |

## API
가입 API(`POST /api/v1/members`)와 로그인 API(`POST /api/v1/auth/login`)의 요청에 아래 필드를 더한다. 다른 필드와 응답은 그대로다. 탈퇴 API는 바뀌지 않는다.

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| `nonce` | string | Apple이면 예 | 앱이 Apple 로그인마다 새로 만든 nonce의 원래 값. 앱은 이 값의 SHA-256 해시를 소문자 16진수로 Apple에 보낸다. 카카오이면 보내지 않아도 되고, 보내도 쓰지 않는다 |

Apple 로그인의 요청:

```json
{
  "provider": "APPLE",
  "providerToken": "Apple ID 토큰",
  "nonce": "nonce의 원래 값"
}
```

Apple 가입의 요청:

```json
{
  "provider": "APPLE",
  "providerToken": "Apple ID 토큰",
  "nonce": "nonce의 원래 값",
  "nickname": "콩이 누나",
  "profileIcon": "ICON_1",
  "termsAgreed": true,
  "privacyAgreed": true,
  "ageConfirmed": true
}
```

nonce가 없는 Apple 요청의 응답 (400):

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
        "field": "nonce",
        "reason": "Apple 로그인에는 nonce가 필요합니다."
      }
    ]
  }
}
```

새 오류 코드는 없다.

## 데이터 변경
DB와 설정은 바뀌지 않는다.
