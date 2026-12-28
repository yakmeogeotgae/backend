# Spec: 가입의 횟수 제한과 Apple 공개 키 보관

- 상태: 승인
- 관련: ADR-0010, ADR-0028, `docs/spec/15-kakao-signup.md`, `docs/spec/19-apple-signup-login.md`, `docs/spec/241-server-image.md`, `docs/spec/255-block-malicious-ip.md` (기획 없음)

## 목표
한 IP가 가입을 계속 보내도 서버가 카카오와 Apple에 그만큼 묻지 않는다. Apple의 공개 키를 잠깐 받지 못해도 Apple 가입과 로그인이 된다.

## 범위
- 할 것:
  - 가입 API(`/api/v1/members`)에 로그인과 같은 횟수 제한을 둔다. 횟수는 로그인과 따로 센다(담당자 결정). 새 회원은 로그인과 가입을 이어서 부르고, 가족은 같은 IP에서 함께 가입하는 경우가 있다
  - 서버가 Apple에서 받은 공개 키의 목록을 메모리에 두고 쓴다. 목록에 없는 키 ID가 온 때만 다시 받는다. `docs/spec/19-apple-signup-login.md`의 "확인할 때마다 조회한다"를 대신한다
- 안 할 것:
  - IPv6 주소를 앞 64비트로 묶어 세기(담당자 결정). IPv6 주소를 바꿔 가며 보내는 요청은 주소마다 따로 센다
  - 받아 둔 공개 키를 시간이 지나면 버리기. Apple이 목록에서 뺀 키로 서명한 ID 토큰은 목록을 다시 받거나 서버를 다시 켤 때까지 받는다
  - 모르는 키 ID로 Apple에 다시 묻는 횟수를 따로 제한하기. 모르는 키 ID를 보낼 때마다 Apple에 묻는다. 로그인과 가입의 횟수 제한이 IP마다 막는다
  - 받아 둔 키가 없을 때 함께 온 요청을 하나로 묶기. 요청마다 Apple에 묻고 결과는 같다
  - IP를 차단하는 기준 바꾸기. 가입에서 429를 1분 동안 30번 받은 IP도 로그인처럼 차단된다(`docs/spec/255-block-malicious-ip.md` AC-3)
  - 카카오 토큰의 확인 바꾸기. 카카오에는 지금처럼 요청마다 묻는다
- 먼저 필요: 없음

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | [문서] 한 IP가 가입 API를 잇달아 부른다 | 5번까지 서버에 전달하고 6번째는 429로 거절한다. 그 뒤에는 12초마다 1번 받는다. 로그인의 제한(`docs/spec/241-server-image.md` AC-14)과 같은 값이다 |
| AC-2 | [문서] 한 IP가 로그인 API의 5번을 다 쓴 뒤 바로 가입 API를 부른다 | 가입은 5번까지 서버에 전달한다 |
| AC-3 | 받아 둔 목록에 있는 키로 서명한 Apple ID 토큰을 확인한다 | Apple에 묻지 않고 확인한다 |
| AC-4 | 받아 둔 목록에 없는 키 ID의 Apple ID 토큰이 온다 | Apple에서 목록을 다시 받는다. 새 목록에 그 키가 있으면 확인하고, 없으면 지금처럼 401 `DEFAULT_UNAUTHENTICATED`로 거절한다 |
| AC-5 | AC-4에서 Apple이 목록을 주지 못한다 | 지금처럼 503 `AUTH_PROVIDER_UNAVAILABLE`로 거절한다. 받아 둔 목록은 그대로여서, 그 목록의 키로 서명한 ID 토큰은 계속 확인한다 |

AC-3부터 AC-5까지는 ID 토큰을 확인하는 가입, 로그인, 탈퇴에 모두 적용한다. 탈퇴인 경우에는 AC-4와 AC-5의 거절 대신 `docs/spec/68-apple-token-revoke.md` AC-4처럼 해지만 건너뛰고 탈퇴한다.

## API
새 엔드포인트와 새 오류 코드는 없다. 한 IP가 `POST /api/v1/members`를 한꺼번에 부르면 지금은 22번째부터, 바뀐 뒤에는 6번째부터 429 `DEFAULT_TOO_MANY_REQUESTS`로 답한다. 응답의 모양은 `docs/spec/241-server-image.md`와 같다.
