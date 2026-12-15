# Spec: 복용 기록 취소

- 상태: 승인
- 관련: `docs/domain/medication.md` R-MED-11, R-MED-13, R-MED-15, R-MED-16, `features/dose.md` 취소하고 다시 기록한다, `policy/dose.md` DOSE-7 취소, DOSE-8 취소 뒤의 상태, DOSE-15 건너뛰기

## 목표
구성원이 자신이 남긴 먹임이나 건너뛰기를 취소하고, 그 복용에 다시 기록하거나 건너뛴다. 앱은 복용 목록에서 어느 기록이 내 것인지 안다.

## 범위
- 할 것:
  - 서버가 기록을 남긴 회원의 취소 요청으로 그 기록을 없앤다
  - 서버가 남의 기록과 예정한 날이 지난 기록의 취소를 거절한다
  - 기록의 `recorder`에 누른 회원의 id(`memberId`)를 더한다
- 안 할 것:
  - 취소한 흔적("취소됨")과 복용의 상세(DOSE-7, 2차)
  - 취소 알림(NOTI-11). 알림 에픽(#8)에서 한다
  - 기록이 없고 예정한 날도 지난 복용의 취소 구분. 404가 먼저다
  - 남의 기록을 예정한 날이 지난 뒤에 취소하는 경우의 구분. 409 `DOSE_RECORD_CLOSED`가 먼저다
  - 같은 기록을 두 번 취소하는 겹친 요청의 구분. 뒤의 요청은 기록이 없어 404다
- 먼저 필요: 없음

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 구성원이 자신이 남긴 먹임이나 건너뛰기를 예정한 날의 밤 12시 전에 취소한다. 먹임, 건너뛰기, 밤 11시 59분을 확인한다 (DOSE-7) | 200. 그 복용에 기록이 없다 |
| AC-2 | 기록을 취소한 복용을 목록에서 본다. 지금이 예정 시각에서 1시간 0분인 경우와 1시간 1분인 경우를 확인한다 (DOSE-8) | `progressStatus`가 각각 `PENDING`, `MISSED`이고 `record`가 없다 |
| AC-3 | 기록을 취소한 복용에 예정한 날의 밤 12시 전에 다시 먹임을 기록하거나 건너뛴다. 다른 구성원이 하는 경우도 같다 (DOSE-8) | 201. 새 기록이 남는다 |
| AC-4 | 다른 구성원이 남긴 기록을 취소한다. 가족장이 하는 경우도 같다 (DOSE-7) | 403 `DEFAULT_FORBIDDEN`. 기록이 남아 있다 |
| AC-5 | 예정한 날의 다음 날 0시부터 취소한다. 밤 11시 30분의 복용의 기록을 다음 날 0시 0분에 취소하는 경우를 확인한다 (DOSE-7) | 409 `DOSE_RECORD_CLOSED`. 기록이 남아 있다 |
| AC-6 | 기록이 없는 복용의 기록을 취소한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-7 | 복용이 없거나 삭제됐거나, 처방이 삭제됐거나, 다른 가족의 복용이다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-8 | 그 가족의 구성원이 아닌 회원이 취소한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-9 | 복용 목록, 기록의 201 응답, `DOSE_ALREADY_RECORDED`의 `error.data`에서 기록을 본다. 누른 사람이 탈퇴한 경우를 확인한다 | `record.recorder.memberId`가 누른 회원의 id다. 누른 사람이 탈퇴했으면 `memberId`가 없다 |

## API
### 기록 취소
`DELETE /v1/families/{familyId}/doses/{doseId}/record`

요청 헤더에 액세스 토큰이 필요하다. 요청 본문이 없다. 먹임과 건너뛰기를 모두 이 경로로 취소한다. 복용마다 기록은 많아야 하나라 `record`는 단수다.

응답 200.

```json
{
  "result": "SUCCESS",
  "data": null,
  "error": null
}
```

| 상황 | 응답 |
|---|---|
| 복용이 없거나 삭제됐거나, 처방이 삭제됐거나, 다른 가족의 복용이다 | 404 `DEFAULT_NOT_FOUND` |
| 그 가족의 구성원이 아니다 | 404 `DEFAULT_NOT_FOUND` |
| 그 복용에 기록이 없다 | 404 `DEFAULT_NOT_FOUND` |
| 예정한 날의 다음 날 0시부터다 | 409 `DOSE_RECORD_CLOSED` |
| 다른 구성원이 남긴 기록이다 | 403 `DEFAULT_FORBIDDEN` |

### 기록의 누른 사람
복용 목록(`GET /v1/families/{familyId}/doses`)의 `record`, 기록(`POST .../record`, `POST .../skip`)의 201 응답, `DOSE_ALREADY_RECORDED`의 `error.data`에서 `recorder`에 `memberId`가 더해진다.

```json
{
  "memberId": 5,
  "nickname": "아빠",
  "profileIcon": "ICON_1"
}
```

누른 사람이 탈퇴했으면 `recorder`는 지금과 같다.

```json
{
  "nickname": "탈퇴한 회원"
}
```

## 정해야 할 것
없음
