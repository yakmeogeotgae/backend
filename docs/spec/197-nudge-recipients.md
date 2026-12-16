# Spec: 잔소리 받을 사람 목록 보기

- 상태: 승인
- 관련: `docs/domain/notification.md` R-NOTI-4, R-NOTI-5, `docs/spec/196-nudge-send.md`, `policy/notification.md` NOTI-4 잔소리, NOTI-16 잔소리 횟수 제한, 앱 화면 `C2-NudgeSheet`

## 목표
구성원이 잔소리를 보내기 전에 누구에게 지금 보낼 수 있고, 대기 중인 구성원에게는 언제 다시 보낼 수 있는지 알 수 있게 한다.

## 범위
- 할 것:
  - 요청한 회원을 뺀 구성원과, 대기 중이면 다시 보낼 수 있는 시각을 돌려주는 API
- 안 할 것:
  - 잔소리를 보낼 수 있는 복용인지의 확인. 잔소리를 보낼 때 확인한다 (#196)
  - 목록의 순서. 서버는 순서를 보장하지 않는다
  - 목록을 본 뒤 보내기 전에 다른 구성원이 먼저 보낸 경우의 처리. 목록에는 보낼 수 있다고 나왔어도 보낼 때 429 `NUDGE_RECEIVER_WAITING`으로 거절된다
  - 가족에서 나간 회원이 10분 안에 다시 참여한 경우의 처리. 앞에서 받은 잔소리의 대기가 그대로 보인다
  - 대기 중인지 찾는 조회의 인덱스. 느린지 측정하지 않았다
- 먼저 필요: 잔소리 보내기 (#196)

## 수용 기준
따로 적지 않으면 가족에는 누나, 엄마, 아빠가 있고, 잔소리를 받은 사람은 없다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 누나가 목록을 본다 (NOTI-4) | 200. 엄마와 아빠가 회원 id, 닉네임, 프로필 아이콘과 함께 나온다. 누나는 없고, 두 사람 모두 `availableAt`이 없다 |
| AC-2 | 누나가 8시 5분 0초에 아빠에게 보냈다. 엄마가 8시 14분 59초에 목록을 본다 (NOTI-16) | 누나와 아빠가 나온다. 아빠의 `availableAt`은 8시 15분 0초이고, 누나는 `availableAt`이 없다 |
| AC-3 | AC-2에서 엄마가 8시 15분 0초에 목록을 본다 (NOTI-16) | 아빠의 `availableAt`이 없다 |
| AC-4 | 아빠가 다른 가족에서 5분 전에 잔소리를 받았다. 누나가 이 가족의 목록을 본다 (NOTI-16) | 아빠의 `availableAt`이 없다 |
| AC-5 | 가족에 누나만 있다 | 200. 빈 목록이다 |
| AC-6 | 구성원이 아닌 회원이 목록을 본다 | 404 `DEFAULT_NOT_FOUND` |

## API
### `GET /v1/families/{familyId}/nudge-receivers`
로그인이 필요하다. 구성원이면 누구나 본다.

응답은 200이다. 엄마가 본 예다.

```json
{
  "result": "SUCCESS",
  "data": [
    {
      "memberId": 4,
      "nickname": "누나",
      "profileIcon": "ICON_1"
    },
    {
      "memberId": 5,
      "nickname": "아빠",
      "profileIcon": "ICON_3",
      "availableAt": "2026-12-17T08:15:00"
    }
  ]
}
```

- `memberId`: 잔소리를 보낼 때 `receiverIds`에 넣는 값이다
- `availableAt`: 다시 보낼 수 있는 시각. 잔소리를 받은 시각에서 10분 뒤다(NOTI-16). 대기 중일 때만 있고, 없으면 지금 보낼 수 있다. `NUDGE_RECEIVER_WAITING`의 `availableAt`과 같은 값이다

| 코드 | 상태 | 상황 |
|---|---|---|
| `DEFAULT_NOT_FOUND` | 404 | 가족이 없거나 삭제됐다. 요청한 회원이 구성원이 아니다 |
