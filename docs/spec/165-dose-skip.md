# Spec: 복용 건너뛰기

- 상태: 승인
- 관련: `docs/domain/medication.md` R-MED-11, R-MED-13, R-MED-16, R-MED-27, `docs/spec/164-dose-give.md`, `features/dose.md` 건너뛴다, `policy/dose.md` DOSE-3 동시 기록, DOSE-4 중복 기록 안내, DOSE-15 건너뛰기, `decisions/log.md` D-159

## 목표
구성원이 일부러 먹이지 않는 복용을 건너뛰고, 가족이 복용 목록에서 건너뜀과 건너뛴 사람, 사유를 본다.

## 범위
- 할 것:
  - 서버가 구성원의 건너뛰기 기록을 사유와 함께 남긴다. 놓친 복용도 건너뛴다
  - 서버가 기간 밖의 건너뛰기와 중복 기록을 거절하고, 중복이면 먼저 한 기록을 알려 준다
  - 복용 목록이 건너뜀(`SKIPPED`)과 사유를 보여 준다
- 안 할 것:
  - 예정한 날보다 전의 건너뛰기 거절. 그 복용은 그날 0시에 생겨(R-MED-26) 전날에는 404다
  - 사유의 공백 정리. 빈 문자열과 공백만 있는 사유도 보낸 그대로 남는다
  - 건너뛰기 알림(NOTI-12). 알림 에픽(#8)에서 한다
  - 취소(#166)
- 먼저 필요: 없음

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 구성원이 예정한 날의 0시부터 다음 날 0시 전까지 건너뛴다. 저녁 8시의 복용을 0시 0분에, 아침 8시의 놓친 복용을 9시 1분에 건너뛰는 경우를 확인한다 (DOSE-15) | 201. 응답에 `API`의 기록이 있다. 종류는 `SKIPPED`, 누른 사람은 요청한 회원, 누른 시각은 요청을 받은 시각이다 |
| AC-2 | 사유 없이 건너뛰거나, 200자의 사유로 건너뛴다. 조건마다 확인한다 (DOSE-15) | 201. 사유가 없으면 응답에 `reason`이 없고, 있으면 보낸 그대로다 |
| AC-3 | 사유가 201자다 (DOSE-15) | 400 `DEFAULT_VALIDATION_FAILED`. 필드는 `reason`이다. 기록이 없다 |
| AC-4 | 예정한 날의 다음 날 0시부터 건너뛴다 (DOSE-15) | 409 `DOSE_RECORD_CLOSED`. 기록이 없다 |
| AC-5 | 먹임을 기록한 복용을 건너뛴다 (DOSE-3, DOSE-4) | 409 `DOSE_ALREADY_RECORDED`. `error.data`가 먼저 한 먹임이다. 기록은 먼저 한 것 하나다 |
| AC-6 | 건너뛴 복용에 먹임을 기록하거나 다시 건너뛴다. 조건마다 확인한다 (DOSE-3, DOSE-4) | 409 `DOSE_ALREADY_RECORDED`. `error.data`가 먼저 한 건너뛰기이고 사유가 있다. 기록은 먼저 한 것 하나다 |
| AC-7 | 건너뛴 복용을 목록에서 본다. 예정 시각 1시간 전과 1시간 1분 뒤의 지금을 확인한다 (DOSE-15, D-159) | `progressStatus`가 `SKIPPED`이고 `record`에 누른 사람, 누른 시각, 사유가 있다 |
| AC-8 | 복용이 없거나 삭제됐거나, 처방이 삭제됐거나, 다른 가족의 복용이거나, 그 가족의 구성원이 아닌 회원이 건너뛴다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-9 | 먹임 기록(`POST .../record`)에 `type`을 `SKIPPED`로 보낸다 | 400 `DEFAULT_VALIDATION_FAILED`. 필드는 `type`이다. 기록이 없다 |

## API
### 건너뛰기
`POST /v1/families/{familyId}/doses/{doseId}/skip`

요청 헤더에 액세스 토큰이 필요하다. 건너뛰기는 먹임 기록(`POST .../record`)과 다른 경로다. `docs/spec/164-dose-give.md`의 "건너뛰기는 같은 경로에 `type`을 `SKIPPED`로 보낸다"는 이 경로가 대신한다(티켓 담당자의 결정, #165). 먹임 요청에 건너뛰기만 쓰는 사유가 생기지 않게 하기 위해서다.

경로에 동사 `skip`을 쓴다. 건너뛰기가 만드는 자원은 먹임과 같은 기록(`record`)이라, 경로에 붙일 다른 명사가 없다.

`reason`은 선택이고 200자 이하다(DOSE-15).

```json
{
  "reason": "병원에서 저녁 약은 먹이지 말라고 함"
}
```

응답 201. 모양은 먹임 기록의 응답과 같고 `reason`이 더해진다.

```json
{
  "result": "SUCCESS",
  "data": {
    "type": "SKIPPED",
    "recorder": {
      "nickname": "누나",
      "profileIcon": "ICON_2"
    },
    "recordedAt": "2026-12-14T14:00:00",
    "reason": "병원에서 저녁 약은 먹이지 말라고 함"
  }
}
```

| 상황 | 응답 |
|---|---|
| `reason`이 200자를 넘는다 | 400 `DEFAULT_VALIDATION_FAILED` |
| 예정한 날의 다음 날 0시부터다 | 409 `DOSE_RECORD_CLOSED` |
| 그 복용에 기록이 이미 있다 | 409 `DOSE_ALREADY_RECORDED` |

`DOSE_ALREADY_RECORDED`의 `error.data`는 먹임 기록과 같이 먼저 한 기록이다. 먼저 한 것이 건너뛰기이면 `type`이 `SKIPPED`이고 `reason`이 있다.

### 먹임 기록 (#164)
`POST /v1/families/{familyId}/doses/{doseId}/record`의 요청은 그대로다. `type`은 `GIVEN`만 받는다. 먹임 기록의 응답과 `DOSE_ALREADY_RECORDED`의 `error.data`에 먼저 한 건너뛰기의 `reason`이 있다.

### 복용 목록 (#163)
`GET /v1/families/{familyId}/doses`의 복용에 아래가 바뀐다.

- `progressStatus`에 `SKIPPED`가 더해진다. 건너뛰었으면 예정 시각에서 지난 시간과 관계없이 `SKIPPED`다.
- 건너뛴 복용의 `record`에 `reason`이 있다.

```json
{
  "id": 102,
  "petId": 7,
  "petName": "보리",
  "petIcon": "ICON_1",
  "medicineId": 3,
  "medicineName": "아포퀠 5.4mg",
  "unit": "TABLET",
  "amount": 1.0,
  "scheduledAt": "2026-12-14T20:00:00",
  "progressStatus": "SKIPPED",
  "record": {
    "type": "SKIPPED",
    "recorder": {
      "nickname": "누나",
      "profileIcon": "ICON_2"
    },
    "recordedAt": "2026-12-14T14:00:00",
    "reason": "병원에서 저녁 약은 먹이지 말라고 함"
  }
}
```

## 데이터 변경
마이그레이션 `V202612141948__add_dose_record_reason.sql`

`dose_record`에 컬럼을 더한다.

| 컬럼 | 값 |
|---|---|
| `reason` | 사유. 200자 이하. 선택 |

`type`에 `SKIPPED`가 더해진다. `type`에는 값을 제한하는 제약이 없어 바꾸지 않는다.
