# Spec: 처방 수정

- 상태: 승인
- 관련: ADR-0005, ADR-0008, ADR-0013, ADR-0018, ADR-0019, `docs/domain/medication.md` R-MED-4, R-MED-5, R-MED-20, R-MED-21, R-MED-22, R-MED-23, `docs/spec/123-prescription-create.md`, `features/prescription.md` 처방을 수정한다, `policy/prescription.md` RX-5 계속 먹이는 약, RX-11 반복 일정, RX-14 처방 수정, RX-15 용량 단위와 양, RX-18 약과 처방의 관리 권한, `policy/pet.md` PET-6 별로 보내기

## 목표
가족의 구성원이 처방의 반복 일정, 복용 시각과 양, 끝나는 날을 고친다. 며칠마다로 고칠 때는 다음에 먹일 날을 골라 그날부터 센다.

## 범위
- 할 것:
  - 처방을 수정하는 API
  - 며칠마다의 기준일. 처방을 걸 때는 시작일로 채우고, 처방 걸기의 응답에도 내보낸다
- 안 할 것:
  - 시각과 반복의 변경을 다음 날부터 적용하는 일(RX-14) (티켓 담당자의 결정). 처방은 지금의 일정 하나만 가지고, 수정은 일정을 바로 바꾼다. 오늘의 복용을 원래 시각으로 남기는 일은 복용 에픽(#7)이 오늘의 복용을 미리 만들어 두는 방식으로 한다
  - 양의 변경을 아직 처리하지 않은 복용에 바로 적용하는 일(RX-14). 복용 에픽(#7)에서 한다
  - 지난 복용과 기록을 그대로 두는 일(R-MED-9). 복용이 아직 없다. 복용 에픽(#7)에서 한다
  - 약과 시작일의 수정. 기획이 고칠 수 있는 값으로 정하지 않았다(RX-14)
  - 반복 방식에 쓰지 않는 값의 거절. 예: `DAILY`에 `nextDoseDate`를 보내면 무시하고 저장하지 않는다 (123의 범위와 같다)
  - 기준일이 시작일보다 앞인 요청의 거절. 예: 시작일이 12월 20일인 처방을 12월 14일부터 며칠마다로 고친다. 받아서 저장한다. 시작일 전에는 복용이 생기지 않는다(R-MED-7)
  - 한 처방의 수정 요청 둘이 동시에 오는 경우의 처리 (티켓 담당자의 결정). 한 요청이 500으로 실패하거나, 두 요청의 복용 시각이 섞이는 경우가 있다
  - 숫자가 아닌 가족 id, 반려동물 id, 처방 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
- 먼저 필요: #123 (병합됨), #126 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "거절"은 400 `DEFAULT_VALIDATION_FAILED`이고, `error.data`에 어긋난 요청 필드의 이름(`field`)과 사유가 있고, 처방은 바뀌지 않는다. "오늘"은 요청을 받은 때의 한국 날짜다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 구성원이 그 가족의 반려동물의 처방에서 반복 일정, 복용 시각과 양, 끝나는 날을 고친다. 가족장과 가족장이 아닌 구성원에서 각각 확인한다 (RX-14, RX-18) | 200. 응답에 처방의 id, 반려동물의 id, 약의 id, 새 반복 일정, 새 복용 시각과 양, 시작일, 새 끝나는 날이 있다. 반려동물, 약, 시작일은 바뀌지 않는다 |
| AC-2 | 복용 시각을 빼고, 더하고, 남은 시각의 양을 바꾼다. 예: 08:00에 1, 20:00에 0.5를 09:00에 0.5, 20:00에 1로 고친다 (RX-14) | 200. 처방의 복용 시각은 보낸 시각과 양만 있다. 응답의 복용 시각은 이른 시각부터 있다 |
| AC-3 | 앞의 수정에서 뺀 시각을 다음 수정에서 다시 넣는다. 예: 08:00을 뺀 뒤 08:00을 다시 넣는다 (RX-14) | 200. 처방에 08:00이 있다 |
| AC-4 | 반복 일정을 며칠마다로 고치고, 다음에 먹일 날로 내일을 고른다 (RX-14) | 200. 그날이 기준일이다. 응답의 `intervalStartDate`는 그날이다 |
| AC-5 | 며칠마다로 고치는데 다음에 먹일 날이 오늘이거나 어제다. 다음에 먹일 날이 요청에 없거나 `null`이다. 조건마다 거절한다 (RX-14) | 거절한다. `field`는 `nextDoseDate`다 |
| AC-6 | 이미 며칠마다인 처방의 양만 고친다 (티켓 담당자의 결정) | AC-4, AC-5와 같다. 며칠마다이면 다음에 먹일 날을 늘 보낸다 |
| AC-7 | 반복 일정을 매일, 요일 지정, 매달 같은 날로 고친다. 방식마다 확인한다 (RX-11, RX-14) | 200. 그 방식과 방식의 값을 저장한다. 응답에는 그 방식이 쓰는 값만 있다 |
| AC-8 | 고친 반복 일정, 복용 시각, 양이 123:AC-3, 123:AC-5, 123:AC-6에서 거절하는 값이다. 조건마다 거절한다 (RX-11, RX-15) | 거절한다. `field`는 123의 그 기준과 같다 |
| AC-9 | 끝나는 날을 어제로 고친다 (RX-14) | 거절한다. `field`는 `endDate`다. 오늘과 내일은 받는다 |
| AC-10 | 시작일이 오늘보다 뒤인 처방의 끝나는 날을 시작일의 전날로 고친다 (R-MED-20) | 거절한다. `field`는 `endDate`다. 시작일과 같은 날은 받는다 |
| AC-11 | 끝나는 날이 있는 처방에 끝나는 날을 요청에서 빼거나 `null`로 보낸다 (RX-5) | 200. 끝나는 날이 없어지고, 응답에 `endDate`가 없다 |
| AC-12 | 그 가족의 구성원이 아닌 회원이 고친다. 없는 가족이나 삭제된 가족의 처방을 고친다. 조건마다 확인한다 (RX-18) | 404 `DEFAULT_NOT_FOUND`. 처방은 바뀌지 않는다 |
| AC-13 | 반려동물이 없거나, 삭제됐거나, 다른 가족의 반려동물이거나, 별로 보낸 반려동물이다. 조건마다 확인한다 (PET-6) | 404 `DEFAULT_NOT_FOUND`. 처방은 바뀌지 않는다 |
| AC-14 | 처방이 없거나 그 반려동물의 처방이 아니다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND`. 처방은 바뀌지 않는다 |
| AC-15 | `repeatType`, `doseTimes`, `time`, `amount`가 요청에 없거나 `null`이다. `doseTimes`가 비었다. `repeatType`이나 `weekdays`의 값이 정한 값이 아니다. 필드마다, 조건마다 거절한다 | 거절한다 |
| AC-16 | 며칠마다로 처방을 건다 (RX-11) | 201. 시작일이 기준일이다. 응답의 `intervalStartDate`는 시작일이다 |
| AC-17 | 종료한 처방을 고친다 (티켓 담당자의 결정) | 404 `DEFAULT_NOT_FOUND`. 처방은 바뀌지 않는다 |

## API
요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id, `{petId}`는 반려동물의 id, `{prescriptionId}`는 처방의 id다.

```
Authorization: Bearer 액세스 토큰
```

### 처방 수정
`PUT /v1/families/{familyId}/pets/{petId}/prescriptions/{prescriptionId}`

고칠 수 있는 값(반복 일정, 복용 시각, 끝나는 날)을 통째로 바꾼다. 약과 시작일은 고칠 수 없어 요청에 없다.

요청. `repeatType`, `doseTimes`는 필수이고, `endDate`는 선택이다. `endDate`를 빼거나 `null`로 보내면 끝나는 날이 없어진다. 반복 방식의 값과 `doseTimes`의 모양은 `docs/spec/123-prescription-create.md`의 처방 걸기와 같다. `nextDoseDate`는 `repeatType`이 `EVERY_N_DAYS`이면 필수이고, 내일이나 그 뒤의 `YYYY-MM-DD` 형식 날짜다.

```json
{
  "repeatType": "EVERY_N_DAYS",
  "intervalDays": 3,
  "nextDoseDate": "2026-12-15",
  "doseTimes": [
    { "time": "09:00", "amount": 0.5 },
    { "time": "20:00", "amount": 1 }
  ],
  "endDate": "2026-12-31"
}
```

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": {
    "id": "10",
    "petId": "7",
    "medicineId": "3",
    "repeatType": "EVERY_N_DAYS",
    "intervalDays": 3,
    "intervalStartDate": "2026-12-15",
    "doseTimes": [
      { "time": "09:00", "amount": 0.5 },
      { "time": "20:00", "amount": 1.0 }
    ],
    "startDate": "2026-12-08",
    "endDate": "2026-12-31"
  },
  "error": null
}
```

- 응답의 `intervalStartDate`는 기준일이다. `repeatType`이 `EVERY_N_DAYS`가 아니면 내보내지 않는다.
- 처방 걸기(`POST /v1/families/{familyId}/pets/{petId}/prescriptions`)의 응답에도 `intervalStartDate`가 같은 규칙으로 있다.

### 오류 코드
새 오류 코드는 없다. `DEFAULT_VALIDATION_FAILED`(400), `DEFAULT_MALFORMED_REQUEST`(400), `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_NOT_FOUND`(404)를 쓴다.

## 데이터 변경
마이그레이션 `V202612132012`.

| 테이블 | 변경 |
|---|---|
| `prescription` | `interval_start_date`(`DATE`)를 더한다. 이미 있는 `EVERY_N_DAYS` 행은 `start_date`로 채운다 |
| `prescription_dose_time` | (`prescription_id`, `dose_time`)의 유일 제약을 지우고, 삭제되지 않은(`status`가 `ACTIVE`) 행에만 거는 부분 유일 인덱스로 바꾼다(R-MED-5). 수정은 처방의 복용 시각을 모두 삭제 상태로 바꾸고 새로 넣는다 |
