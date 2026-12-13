# Spec: 반려동물의 처방 목록 보기

- 상태: 승인
- 관련: ADR-0005, ADR-0018, ADR-0019, `docs/domain/medication.md` R-MED-3, R-MED-9, `docs/spec/123-prescription-create.md`, `docs/spec/125-prescription-update.md`, `docs/spec/126-prescription-end.md`, `docs/spec/128-prescription-delete.md`, `docs/spec/130-medicine-delete.md`, `features/prescription.md` 처방을 종료한다, `policy/prescription.md` RX-3 처방의 상세, RX-4 처방의 독립, RX-6 종료와 재활성화, RX-20 잘못 건 처방의 삭제

## 목표
가족의 구성원이 반려동물에게 건 처방을 일정까지 본다. 진행 중인 처방과 종료한 처방을 상태로 구분한다.

## 범위
- 할 것:
  - 반려동물의 처방 목록 API
  - 처방 응답에 상태, 약 이름, 단위 넣기. 처방 걸기와 수정의 응답도 같은 모양이다
- 안 할 것:
  - 처방 하나를 보는 API. 처방 수정 화면도 목록의 응답을 쓴다 (티켓을 나눌 때의 결정)
  - 종료한 처방만 따로 주는 API와 상태로 거르기 (티켓 담당자의 결정)
  - 응답에 종료한 시각 넣기 (티켓 담당자의 결정)
  - 응답에 약의 메모 넣기
  - 끝나는 날이 지난 처방을 종료하기(#131). 그 전에는 끝나는 날이 지나도 상태가 `ACTIVE`다
  - 목록의 순서. 서버는 순서를 보장하지 않는다
  - 목록을 나눠 주기(페이지). 서버는 반려동물의 처방을 한 번에 모두 준다
  - 별로 보낸 반려동물의 처방 목록. 반려동물을 찾지 못해 404다
  - 목록 조회와 같은 처방의 수정이나 삭제가 겹치는 경우의 처리. 처방의 값과 복용 시각의 시점이 다른 응답이 나가는 경우가 있다. 저장한 값은 바뀌지 않는다
  - 숫자가 아닌 가족 id, 반려동물 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
- 먼저 필요: #123, #126 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 진행 중인 처방과 종료한 처방이 있는 반려동물의 목록을 구성원이 요청한다. 같은 가족의 다른 반려동물에도 처방이 있다 (RX-3, RX-4, RX-6) | 200. 두 처방이 모두 있고 상태는 각각 `ACTIVE`와 `ENDED`다. 처방마다 약 id, 약 이름, 단위, 반복 일정, 복용 시각과 양, 시작일이 있고, 끝나는 날은 정한 처방에만 있다. 복용 시각은 이른 시각부터 있다. 다른 반려동물의 처방은 없다 |
| AC-2 | 처방을 삭제한 반려동물의 목록을 요청한다 (RX-20) | 200. 삭제한 처방은 없다 |
| AC-3 | 처방을 건 적이 없는 반려동물의 목록을 요청한다 | 200. 빈 목록이다 |
| AC-4 | 그 가족의 구성원이 아닌 회원이 요청한다. 없는 가족이나 삭제된 가족의 목록을 요청한다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-5 | 반려동물이 없거나, 삭제됐거나, 다른 가족의 반려동물이거나, 별로 보낸 반려동물이다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-6 | 구성원이 처방을 걸거나 수정한다 | 응답에 상태 `ACTIVE`와 그 약의 이름, 단위가 있다 |
| AC-7 | 삭제한 약을 가리키는 처방이 남은 반려동물의 목록을 요청하거나 그 처방을 수정한다. 약의 삭제와 처방 걸기가 동시에 오면 남는다(`docs/spec/130-medicine-delete.md`). 조건마다 확인한다 (티켓 담당자의 결정) | 200. 그 처방에 삭제한 약의 이름과 단위가 있다. 목록에는 다른 처방도 있다 |

## API
요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id, `{petId}`는 반려동물의 id다.

```
Authorization: Bearer 액세스 토큰
```

### 반려동물의 처방 목록
`GET /v1/families/{familyId}/pets/{petId}/prescriptions`

`/prescriptions`의 목록은 종료한 처방도 담는다 (티켓 담당자의 결정). 처방을 종료하는 요청의 경로(`/ended-prescriptions`)는 그대로다.

응답 (200). 처방 하나의 모양은 처방 걸기의 응답(`docs/spec/123-prescription-create.md`)에 `progressStatus`, `medicineName`, `unit`을 더한 것이다. `unit`은 약의 단위다. `progressStatus`는 `ACTIVE`(진행 중)나 `ENDED`(종료)다.

```json
{
  "result": "SUCCESS",
  "data": [
    {
      "id": "10",
      "petId": "7",
      "medicineId": "3",
      "medicineName": "아포퀠 5.4mg",
      "unit": "TABLET",
      "progressStatus": "ACTIVE",
      "repeatType": "WEEKDAYS",
      "weekdays": [
        "MONDAY",
        "THURSDAY"
      ],
      "doseTimes": [
        {
          "time": "08:00",
          "amount": 1.0
        },
        {
          "time": "20:00",
          "amount": 0.5
        }
      ],
      "startDate": "2026-12-01",
      "endDate": "2026-12-31"
    },
    {
      "id": "8",
      "petId": "7",
      "medicineId": "1",
      "medicineName": "심장약",
      "unit": "ML",
      "progressStatus": "ENDED",
      "repeatType": "DAILY",
      "doseTimes": [
        {
          "time": "09:00",
          "amount": 1.0
        }
      ],
      "startDate": "2026-11-01"
    }
  ],
  "error": null
}
```

### 오류 코드
새 오류 코드는 없다. `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_NOT_FOUND`(404)를 쓴다.
