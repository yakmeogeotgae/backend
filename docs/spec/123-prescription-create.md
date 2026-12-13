# Spec: 처방 걸기

- 상태: 승인
- 관련: ADR-0005, ADR-0012, ADR-0018, ADR-0019, `docs/domain/medication.md` R-MED-4, R-MED-5, R-MED-6, R-MED-19, R-MED-20, R-MED-21, `docs/spec/121-medicine-register.md`, `features/prescription.md` 약을 걸어 처방한다, `policy/prescription.md` RX-3 처방의 상세, RX-4 처방의 독립, RX-5 계속 먹이는 약, RX-9 아플 때만 먹이는 약, RX-11 반복 일정, RX-12 시작일, RX-15 용량 단위와 양, RX-17 같은 약의 중복 처방, RX-18 약과 처방의 관리 권한, `policy/pet.md` PET-6 별로 보내기, PET-10 별로 보낸 반려동물 보기

## 목표
가족의 구성원이 가족의 약 목록에 있는 약을 반려동물에게 걸고, 반복 일정, 복용 시각과 양, 시작일, 끝나는 날을 정한다.

## 범위
- 할 것:
  - 처방을 거는 API
- 안 할 것:
  - 처방 목록 보기, 수정, 종료, 다시 활성화, 삭제, 자동 종료 (#124~#133)
  - 처방의 진행 중과 종료 상태. 종료하는 기능이 없어 이 티켓의 처방은 모두 진행 중이다. 상태는 처방 종료(#126)에서 더한다
  - 복용을 만드는 일. 처방을 건 뒤의 시각부터 복용을 만드는 일(RX-12)은 복용 에픽(#7)에서 한다
  - 같은 반려동물의 같은 약을 오늘 먹였거나 건너뛰었을 때 시작일의 기본값을 내일로 하고 알리는 일(RX-12). 복용 에픽(#7)에서 한다
  - 같은 반려동물에게 같은 약을 거는 요청 둘이 동시에 오는 경우의 처리 (티켓 담당자의 결정). 진행 중인 처방이 둘 생기는 경우가 있다(R-MED-6)
  - 반복 방식에 쓰지 않는 값의 거절. 예: `DAILY`에 `intervalDays`를 보내면 무시하고 저장하지 않는다
  - `weekdays`에 같은 요일을 두 번 보낸 요청의 거절. 한 번으로 저장한다
  - 하루의 복용 시각 수의 상한. 정하지 않았다
  - 숫자가 아닌 가족 id, 반려동물 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
- 먼저 필요: #121

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "거절"은 400 `DEFAULT_VALIDATION_FAILED`이고, `error.data`에 어긋난 요청 필드의 이름(`field`)과 사유가 있고, 처방은 생기지 않는다. "오늘"은 요청을 받은 때의 한국 날짜다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 구성원이 그 가족의 반려동물에게 그 가족의 약을 건다. 가족장과 가족장이 아닌 구성원에서 각각 확인한다 (RX-1, RX-3, RX-18) | 201. 응답에 처방의 id, 반려동물의 id, 약의 id, 반복 일정, 복용 시각과 양, 시작일, 끝나는 날이 있다. 처방은 그 반려동물과 그 약을 가리킨다 |
| AC-2 | 반복 방식이 매일, 요일 지정, 며칠마다, 매달 같은 날이다. 방식마다 확인한다 (RX-11) | 201. 그 방식과 방식의 값(요일, 날수, 날짜)을 저장한다. 응답에는 그 방식이 쓰는 값만 있다 |
| AC-3 | 요일 지정에 요일이 없거나 비었다. 며칠마다의 날수가 없거나 1 이하다. 매달 같은 날의 날짜가 없거나 0 이하이거나 32 이상이다. 조건마다 거절한다 (RX-11, 며칠마다의 하한 2일과 날짜의 범위 1~31일은 티켓 담당자의 결정) | 거절한다. `field`는 `weekdays`, `intervalDays`, `dayOfMonth`다. 날수 2, 날짜 1과 31은 받는다 |
| AC-4 | 하루에 시각 여럿을 시각마다 다른 양으로 넣는다. 예: 08:00에 1, 20:00에 0.5 (RX-3, RX-11) | 201. 시각과 양을 모두 저장한다. 응답의 복용 시각은 이른 시각부터 있다 |
| AC-5 | 한 처방에 같은 시각을 두 번 넣는다 (RX-11) | 거절한다. `field`는 `doseTimes`다 |
| AC-6 | 양이 0 이하다. 양의 소수가 둘째 자리 이상이다. 양이 999.9보다 크다. 조건마다 거절한다 (RX-15, 소수 첫째 자리와 상한 999.9는 티켓 담당자의 결정) | 거절한다. `field`는 `amount`다. 0.1, 0.5, 999.9는 받는다 |
| AC-7 | 시작일이 어제다 (RX-12) | 거절한다. `field`는 `startDate`다. 오늘과 내일은 받는다 |
| AC-8 | 끝나는 날이 요청에 없거나 `null`이다 (RX-5) | 201. 끝나는 날 없이 저장하고, 응답에 `endDate`가 없다 |
| AC-9 | 끝나는 날이 시작일보다 앞이다 (티켓 담당자의 결정) | 거절한다. `field`는 `endDate`다. 시작일과 같은 날은 받는다 (RX-9) |
| AC-10 | 그 반려동물에게 같은 약의 처방이 이미 있다 (RX-17) | 409 `PRESCRIPTION_ALREADY_ACTIVE`. 처방은 생기지 않는다 |
| AC-11 | 같은 약을 다른 반려동물에게 건다 (RX-4) | 201 |
| AC-12 | 그 가족의 구성원이 아닌 회원이 건다. 없는 가족이나 삭제된 가족에 건다. 조건마다 확인한다 (RX-18) | 404 `DEFAULT_NOT_FOUND`. 처방은 생기지 않는다 |
| AC-13 | 반려동물이 없거나, 삭제됐거나, 다른 가족의 반려동물이거나, 별로 보낸 반려동물이다. 조건마다 확인한다 (PET-6, PET-10) | 404 `DEFAULT_NOT_FOUND`. 처방은 생기지 않는다 |
| AC-14 | 약이 없거나 다른 가족의 약이다. 조건마다 확인한다 (RX-2) | 404 `DEFAULT_NOT_FOUND`. 처방은 생기지 않는다 |
| AC-15 | `medicineId`, `repeatType`, `doseTimes`, `time`, `amount`, `startDate`가 요청에 없거나 `null`이다. `doseTimes`가 비었다. `repeatType`이나 `weekdays`의 값이 정한 값이 아니다. 필드마다, 조건마다 거절한다 | 거절한다 |

## API
요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id, `{petId}`는 반려동물의 id다.

```
Authorization: Bearer 액세스 토큰
```

`repeatType`은 아래 값 중 하나다 (RX-11).

| 값 | 반복 방식 | 함께 보내는 값 |
|---|---|---|
| `DAILY` | 매일 | 없음 |
| `WEEKDAYS` | 요일 지정 | `weekdays`: 요일의 목록. `MONDAY`~`SUNDAY` |
| `EVERY_N_DAYS` | 며칠마다 | `intervalDays`: 2 이상의 정수. 시작일부터 센다 |
| `MONTHLY` | 매달 같은 날 | `dayOfMonth`: 1~31의 정수 |

- `time`은 `HH:mm` 형식의 시각이다. 다른 형식은 400 `DEFAULT_MALFORMED_REQUEST`다.
- `amount`는 숫자다. 단위는 약의 단위다 (RX-10).
- `startDate`와 `endDate`는 `YYYY-MM-DD` 형식의 날짜다.

### 처방 걸기
`POST /v1/families/{familyId}/pets/{petId}/prescriptions`

요청. `medicineId`, `repeatType`, `doseTimes`, `startDate`는 필수이고, `endDate`는 선택이다.

```json
{
  "medicineId": "3",
  "repeatType": "WEEKDAYS",
  "weekdays": ["MONDAY", "THURSDAY"],
  "doseTimes": [
    { "time": "08:00", "amount": 1 },
    { "time": "20:00", "amount": 0.5 }
  ],
  "startDate": "2026-12-08",
  "endDate": "2026-12-31"
}
```

응답 (201):

```json
{
  "result": "SUCCESS",
  "data": {
    "id": "10",
    "petId": "7",
    "medicineId": "3",
    "repeatType": "WEEKDAYS",
    "weekdays": ["MONDAY", "THURSDAY"],
    "doseTimes": [
      { "time": "08:00", "amount": 1.0 },
      { "time": "20:00", "amount": 0.5 }
    ],
    "startDate": "2026-12-08",
    "endDate": "2026-12-31"
  },
  "error": null
}
```

- 응답의 `weekdays`는 월요일부터 있다.

### 오류 코드
새 오류 코드는 `PRESCRIPTION_ALREADY_ACTIVE`(409, "이 반려동물에게 같은 약의 처방이 이미 있습니다.") 하나다. 그 밖에 `DEFAULT_VALIDATION_FAILED`(400), `DEFAULT_MALFORMED_REQUEST`(400), `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_NOT_FOUND`(404)를 쓴다.

## 데이터 변경
마이그레이션 `V202612081917`.

| 테이블 | 변경 |
|---|---|
| `prescription` | `pet_id`(필수, `pet` 참조), `medicine_id`(필수, `medicine` 참조), `repeat_type`(`VARCHAR(30)`, 필수), `weekdays`(`VARCHAR(70)`. 요일을 쉼표로 이은 값), `interval_days`(`INTEGER`), `day_of_month`(`INTEGER`), `start_date`(`DATE`, 필수), `end_date`(`DATE`)를 더한다. (`pet_id`, `medicine_id`)에 인덱스를 둔다 |
| `prescription_dose_time` (새 테이블) | `BaseEntity`의 컬럼, `prescription_id`(필수, `prescription` 참조), `dose_time`(`TIME`, 필수), `amount`(`NUMERIC(4, 1)`, 필수). `prescription_id`와 `dose_time`의 짝은 유일하다(R-MED-5) |
