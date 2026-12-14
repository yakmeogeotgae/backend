# Spec: 복용 먹임 기록

- 상태: 승인
- 관련: `docs/domain/medication.md` R-MED-11, R-MED-13, R-MED-16, ADR-0022, ADR-0023, `features/dose.md` 먹였다고 기록한다, 놓치고 늦게 기록한다, `policy/dose.md` DOSE-1 대신 기록, DOSE-2 누른 사람, DOSE-3 동시 기록, DOSE-4 중복 기록 안내, DOSE-6 늦은 기록, DOSE-12 미리 기록, DOSE-14 기록의 기한, `policy/member.md` MEM-10 닉네임 변경, MEM-15 탈퇴한 회원의 기록, `policy/family.md` FAM-6 나간 구성원의 기록, FAM-17 가족 안의 이름, `policy/prescription.md` RX-21 종료할 때 남은 복용

## 목표
구성원이 복용에 먹였다고 기록하고, 가족이 복용 목록에서 먹임과 누른 사람, 누른 시각을 본다.

## 범위
- 할 것:
  - 서버가 구성원의 먹임 기록을 남긴다. 직접 먹이지 않은 구성원도 기록한다
  - 서버가 정한 시간 밖의 기록과 중복 기록을 거절하고, 중복이면 먼저 기록한 사람을 알려 준다
  - 복용 목록(#163)이 먹임(`GIVEN`)과 기록을 보여 준다
- 안 할 것:
  - 건너뛰기(#165)와 취소(#166). `type`은 `GIVEN`만 받는다
  - 실제 먹인 시각 고르기(DOSE-13, 2차)
  - 별로 보낸 반려동물의 남은 복용(PET-6)의 기록 거절. 그 복용도 기간 안이면 기록된다
  - 기록한 사람이 같은 복용을 다시 기록하는 경우의 구분. 다른 사람과 같이 409이고 자기 이름을 받는다
  - 기간 밖에서 기록이 있는 복용에 기록하는 경우의 구분. 기간의 409(`DOSE_RECORD_NOT_OPEN`, `DOSE_RECORD_CLOSED`)가 먼저다
  - 기록하는 동안 온 처방, 반려동물, 가족의 삭제 처리. 그 요청이 성공하고 기록이 남는 경우가 있다
- 먼저 필요: 없음

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 구성원이 예정 시각 1시간 전부터 예정 시각에서 1시간 0분까지 사이에 기록한다. 1시간 전 정각과 예정 시각을 확인한다 (DOSE-12) | 201. 응답에 `API`의 기록이 있다. 누른 사람은 요청한 회원이고, 누른 시각은 요청을 받은 시각이다 |
| AC-2 | 놓친 복용에 예정한 날의 밤 12시 전에 기록한다 (DOSE-6, DOSE-14) | 201. 기록이 남는다 |
| AC-3 | 처방이 종료됐고 그 처방의 복용이 남아 있다 (RX-21) | 201. 기록이 남는다 |
| AC-4 | 예정 시각 1시간 전보다 이르다. 0시 30분의 복용을 전날 23시 59분에 기록하는 경우도 같다. 조건마다 확인한다 (DOSE-12) | 409 `DOSE_RECORD_NOT_OPEN`. 기록이 없다 |
| AC-5 | 예정한 날의 다음 날 0시부터 기록한다. 밤 11시 30분의 복용을 다음 날 0시 0분에 기록하는 경우를 확인한다 (DOSE-14) | 409 `DOSE_RECORD_CLOSED`. 기록이 없다 |
| AC-6 | 다른 구성원이 이미 먹임을 기록한 복용에 기록한다 (DOSE-3, DOSE-4) | 409 `DOSE_ALREADY_RECORDED`. `error.data`가 먼저 한 기록이다. 기록은 먼저 한 것 하나다 |
| AC-7 | 두 구성원이 같은 복용에 동시에 기록한다 (DOSE-3) | 하나는 201, 다른 하나는 409 `DOSE_ALREADY_RECORDED`다. 기록은 하나다 |
| AC-8 | 먹임을 기록한 복용을 목록에서 본다. 예정 시각 1시간 전과 1시간 1분 뒤의 지금을 확인한다 (DOSE-2) | `progressStatus`가 `GIVEN`이고 `record`가 있다. 기록이 없는 복용에는 `record`가 없다 |
| AC-9 | 누른 사람이 닉네임을 바꿨거나 가족을 나갔다. 조건마다 확인한다 (MEM-10, FAM-6) | 목록의 `record.recorder`가 그 회원의 지금 닉네임과 프로필 아이콘이다 |
| AC-10 | 누른 사람이 탈퇴했다. 목록과 중복 기록을 확인한다 (MEM-15) | `recorder.nickname`이 `탈퇴한 회원`이고 `recorder.profileIcon`이 없다 |
| AC-11 | 복용이 없거나 삭제됐거나, 처방이 삭제됐거나, 다른 가족의 복용이다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-12 | 그 가족의 구성원이 아닌 회원이 기록한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-13 | `type`이 없거나 `null`이거나, `GIVEN`이 아니다(예: `SKIPPED`). 조건마다 확인한다 | 400 `DEFAULT_VALIDATION_FAILED`. 필드는 `type`이다 |

## API
### 먹임 기록
`POST /v1/families/{familyId}/doses/{doseId}/record`

요청 헤더에 액세스 토큰이 필요하다. 복용마다 기록은 많아야 하나라 `record`는 단수다. 건너뛰기(#165)는 같은 경로에 `type`을 `SKIPPED`로 보내고, 취소(#166)는 같은 경로의 `DELETE`다.

```json
{
  "type": "GIVEN"
}
```

응답 201.

```json
{
  "result": "SUCCESS",
  "data": {
    "type": "GIVEN",
    "recorder": {
      "nickname": "아빠",
      "profileIcon": "ICON_1"
    },
    "recordedAt": "2026-12-14T07:55:00"
  }
}
```

| 상황 | 응답 |
|---|---|
| 예정 시각 1시간 전보다 이르거나, 예정한 날의 0시보다 이르다 | 409 `DOSE_RECORD_NOT_OPEN` |
| 예정한 날의 다음 날 0시부터다 | 409 `DOSE_RECORD_CLOSED` |
| 그 복용에 기록이 이미 있다 | 409 `DOSE_ALREADY_RECORDED` |

`DOSE_ALREADY_RECORDED`의 `error.data`는 먼저 한 기록이고, 모양은 201 응답의 `data`와 같다.

```json
{
  "result": "ERROR",
  "error": {
    "status": 409,
    "code": "DOSE_ALREADY_RECORDED",
    "message": "이미 기록한 복용입니다.",
    "data": {
      "type": "GIVEN",
      "recorder": {
        "nickname": "누나",
        "profileIcon": "ICON_2"
      },
      "recordedAt": "2026-12-14T07:50:00"
    }
  }
}
```

누른 사람이 탈퇴했으면 `recorder`는 아래와 같다.

```json
{
  "nickname": "탈퇴한 회원"
}
```

### 복용 목록 (#163)
`GET /v1/families/{familyId}/doses`의 복용에 아래가 바뀐다.

- `progressStatus`에 `GIVEN`이 더해진다. 기록이 있으면 예정 시각에서 지난 시간과 관계없이 `GIVEN`이다.
- 기록이 있는 복용에 `record`가 있다. 모양은 기록 응답의 `data`와 같다.

```json
{
  "id": 101,
  "petId": 7,
  "petName": "보리",
  "petIcon": "ICON_1",
  "medicineId": 3,
  "medicineName": "아포퀠 5.4mg",
  "unit": "TABLET",
  "amount": 1.0,
  "scheduledAt": "2026-12-14T08:00:00",
  "progressStatus": "GIVEN",
  "record": {
    "type": "GIVEN",
    "recorder": {
      "nickname": "아빠",
      "profileIcon": "ICON_1"
    },
    "recordedAt": "2026-12-14T07:55:00"
  }
}
```

## 데이터 변경
마이그레이션 `V202612141553__add_dose_record.sql`

`dose_record` 테이블을 만든다. 기록을 복용과 다른 테이블에 둔다(티켓 담당자의 결정, #164).

| 컬럼 | 값 |
|---|---|
| `id`, `created_at`, `updated_at`, `status`, `deleted_at` | `BaseEntity`의 컬럼 |
| `dose_id` | 복용. `dose`의 외래 키 |
| `recorder_id` | 누른 사람. `member`의 외래 키 |
| `type` | 기록의 종류. `GIVEN` |
| `recorded_at` | 누른 시각 |

- 한 복용에 삭제하지 않은 기록은 하나다. `dose_id`의 부분 유일 인덱스(`status = 'ACTIVE'`)가 지킨다(R-MED-11).

## 정해야 할 것
없음
