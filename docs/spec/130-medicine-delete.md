# Spec: 약 삭제

- 상태: 승인
- 관련: ADR-0005, ADR-0008, ADR-0018, `docs/domain/medication.md` R-MED-3, R-MED-17, `docs/spec/121-medicine-register.md`, `docs/spec/123-prescription-create.md`, `features/prescription.md` 약을 수정하고 삭제한다, `policy/prescription.md` RX-16 약 이름, RX-18 약과 처방의 관리 권한, RX-19 약 삭제

## 목표
가족장이 처방한 적이 없는 약을 삭제한다.

## 범위
- 할 것:
  - 약을 삭제하는 API
  - `MEDICINE_ALREADY_PRESCRIBED`의 문구를 삭제의 거절에도 맞게 바꾸는 것
- 안 할 것:
  - 반려동물을 삭제할 때 처방을 함께 삭제하는 일(#133). 그 전에는 삭제한 반려동물의 처방이 남아 있어, 그 약은 처방한 적이 있는 것으로 본다
  - 약의 삭제와 그 약의 처방 걸기가 동시에 오는 경우의 처리 (티켓 담당자의 결정). 삭제한 약을 가리키는 처방이 남는 경우가 있다(R-MED-3)
  - 같은 약의 삭제 요청과 수정 요청이 동시에 오는 경우의 처리. 삭제한 약이 남는 경우가 있다
  - 같은 약의 삭제 요청 둘이 동시에 오는 경우의 처리. 두 요청이 모두 성공하는 경우가 있다. 약은 삭제된다
  - 숫자가 아닌 가족 id와 약 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
- 먼저 필요: #123 (병합됨), #129 (개발은 #129가 병합된 뒤에 시작한다. 티켓 담당자의 결정)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "처방한 적이 있는 약"은 삭제하지 않은 처방이 있는 약이다 (RX-19).

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 가족장이 처방한 적이 없는 약을 삭제한다 (RX-18, RX-19) | 200. 약은 삭제 상태가 된다 |
| AC-2 | 가족장이 삭제한 처방만 있는 약을 삭제한다 (RX-19) | 200. 약은 삭제 상태가 된다 |
| AC-3 | 가족장이 처방한 적이 있는 약을 삭제한다 (RX-19) | 409 `MEDICINE_ALREADY_PRESCRIBED`. 약은 삭제되지 않는다 |
| AC-4 | 가족장이 아닌 구성원이 삭제한다 (RX-18) | 403 `DEFAULT_FORBIDDEN`. 약은 삭제되지 않는다 |
| AC-5 | 그 가족의 구성원이 아닌 회원이 삭제한다. 없는 가족이나 삭제된 가족의 약을 삭제한다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND`. 약은 삭제되지 않는다 |
| AC-6 | 약이 없거나, 이미 삭제했거나, 다른 가족의 약이다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-7 | 삭제한 약과 같은 이름으로 다시 등록한다 (RX-16) | 201 |

## API
요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id, `{medicineId}`는 약의 id다.

```
Authorization: Bearer 액세스 토큰
```

### 약 삭제
`DELETE /v1/families/{familyId}/medicines/{medicineId}`

요청 본문이 없다.

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": null,
  "error": null
}
```

### 오류 코드
새 오류 코드는 없다. 약 수정(#129)의 `MEDICINE_ALREADY_PRESCRIBED`(409)를 함께 쓰고, 문구를 "처방한 적이 있는 약은 삭제하거나 이름과 단위를 바꿀 수 없습니다."로 바꾼다 (티켓 담당자의 결정). 그 밖에 `DEFAULT_MALFORMED_REQUEST`(400), `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_FORBIDDEN`(403), `DEFAULT_NOT_FOUND`(404)를 쓴다.
