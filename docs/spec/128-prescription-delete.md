# Spec: 처방 삭제

- 상태: 승인
- 관련: ADR-0005, ADR-0008, ADR-0019, `docs/domain/medication.md` R-MED-6, R-MED-10, `docs/spec/123-prescription-create.md`, `features/prescription.md` 잘못 건 처방을 삭제한다, `policy/prescription.md` RX-17 같은 약의 중복 처방, RX-18 약과 처방의 관리 권한, RX-19 약 삭제, RX-20 잘못 건 처방의 삭제, `policy/pet.md` PET-10 별로 보낸 반려동물 보기

## 목표
가족의 구성원이 반려동물에게 잘못 건 처방을 삭제한다.

## 범위
- 할 것:
  - 처방을 삭제하는 API
- 안 할 것:
  - 사람이 남긴 기록이 있는 처방의 삭제 거절 (RX-20, R-MED-10). 복용과 기록이 아직 없어 모든 처방을 삭제한다. 복용 에픽(#7)에서 더한다
  - 처방 목록에서 삭제한 처방이 빠지는 것의 확인. 처방 목록 API가 아직 없다. 처방 목록 보기(#124)에서 확인한다
  - 약을 수정하거나 삭제할 때 삭제한 처방을 처방한 적이 없는 것으로 보는 일 (RX-19). 약 수정(#129)과 약 삭제(#130)에서 한다
  - 같은 처방의 삭제 요청 둘이 동시에 오는 경우의 처리. 두 요청이 모두 성공하는 경우가 있다. 처방은 삭제된다
  - 숫자가 아닌 가족 id, 반려동물 id, 처방 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
- 먼저 필요: #123 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 구성원이 그 반려동물의 처방을 삭제한다. 가족장과 가족장이 아닌 구성원에서 각각 확인한다 (RX-18, RX-20) | 200. 처방과 그 처방의 복용 시각은 삭제 상태가 된다 |
| AC-2 | 삭제한 처방과 같은 약을 같은 반려동물에게 다시 건다 (RX-17) | 201 |
| AC-3 | 그 가족의 구성원이 아닌 회원이 삭제한다. 없는 가족이나 삭제된 가족의 처방을 삭제한다. 조건마다 확인한다 (RX-18) | 404 `DEFAULT_NOT_FOUND`. 처방은 삭제되지 않는다 |
| AC-4 | 반려동물이 없거나, 삭제됐거나, 다른 가족의 반려동물이거나, 별로 보낸 반려동물이다. 조건마다 확인한다 (PET-10) | 404 `DEFAULT_NOT_FOUND`. 처방은 삭제되지 않는다 |
| AC-5 | 처방이 없거나, 이미 삭제했거나, 경로의 반려동물이 아닌 다른 반려동물의 처방이다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND`. 처방은 삭제되지 않는다 |

## API
요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id, `{petId}`는 반려동물의 id, `{prescriptionId}`는 처방을 걸 때 받은 처방의 id다.

```
Authorization: Bearer 액세스 토큰
```

### 처방 삭제
`DELETE /v1/families/{familyId}/pets/{petId}/prescriptions/{prescriptionId}`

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
새 오류 코드는 없다. `DEFAULT_MALFORMED_REQUEST`(400), `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_NOT_FOUND`(404)를 쓴다.
