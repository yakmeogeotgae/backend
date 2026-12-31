# Spec: 처방 종료

- 상태: 승인
- 관련: ADR-0005, ADR-0018, ADR-0019, `docs/domain/medication.md` R-MED-6, R-MED-9, `docs/spec/109-pet-send-to-star.md`, `docs/spec/123-prescription-create.md`, `features/prescription.md` 처방을 종료한다, 예외, `policy/prescription.md` RX-6 종료와 재활성화, RX-7 종료한 처방의 기록, RX-17 같은 약의 중복 처방, RX-18 약과 처방의 관리 권한, RX-21 종료할 때 남은 복용

## 목표
가족의 구성원이 반려동물에게 더 먹이지 않을 약의 처방을 종료한다. 종료한 처방은 지우지 않고 남고, 같은 약을 그 반려동물에게 다시 걸 수 있다.

## 범위
- 할 것:
  - 처방을 종료하는 API
  - 처방 걸기의 중복 검사(`docs/spec/123-prescription-create.md` AC-10)에서 종료한 처방을 빼기 (RX-17)
- 안 할 것:
  - 종료한 뒤의 시각의 복용과 알림 없애기 (RX-21). 복용 에픽(#7)과 알림 에픽(#8)에서 한다
  - 다시 활성화(#127), 자동 종료(#131), 별로 보낼 때 종료(#132)
  - 처방 응답에 상태와 종료한 시각 넣기. 처방 목록 보기(#124)가 정한다
  - 같은 처방의 종료 요청 둘이 동시에 오는 경우의 처리. 두 요청이 모두 성공하는 경우가 있다. 종료한 시각은 뒤에 끝난 요청의 시각이 된다
  - 처방 종료와 같은 약의 처방 걸기가 겹치는 경우의 처리. 진행 중인 처방이 둘 생기는 경우가 있다(R-MED-6)
  - 별로 보낸 반려동물의 처방 종료. 반려동물을 찾지 못해 404다. 별로 보낼 때의 종료는 #132에서 한다
  - 숫자가 아닌 가족 id, 반려동물 id, 처방 id의 처리. 경로와 본문 모두 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
- 먼저 필요: #123 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "처방은 바뀌지 않는다"는 상태와 종료한 시각이 요청 전과 같다는 뜻이다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 구성원이 그 반려동물의 진행 중인 처방을 종료한다. 가족장과 가족장이 아닌 구성원에서 각각 확인한다 (RX-6, RX-18) | 200. `data`가 `null`이다. 처방의 상태는 종료이고 종료한 시각이 있다. 처방은 삭제 상태가 아니고, 반복 일정, 복용 시각과 양, 시작일, 끝나는 날은 그대로다 (RX-7) |
| AC-2 | 종료한 처방의 약을 같은 반려동물에게 다시 건다 (RX-17) | 201. 진행 중인 처방이 새로 생긴다. 종료한 처방은 그대로다 |
| AC-3 | 이미 종료한 처방을 다시 종료한다 | 404 `DEFAULT_NOT_FOUND`. 처방은 바뀌지 않는다. 종료한 시각도 그대로다 |
| AC-4 | 그 가족의 구성원이 아닌 회원이 종료한다. 없는 가족이나 삭제된 가족의 처방을 종료한다. 조건마다 확인한다 (RX-18) | 404 `DEFAULT_NOT_FOUND`. 처방은 바뀌지 않는다 |
| AC-5 | 반려동물이 없거나, 삭제됐거나, 다른 가족의 반려동물이거나, 별로 보낸 반려동물이다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND`. 처방은 바뀌지 않는다 |
| AC-6 | 처방이 없거나, 삭제됐거나, 같은 가족의 다른 반려동물의 처방이다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND`. 처방은 바뀌지 않는다 |
| AC-7 | 요청에 `prescriptionId`가 없거나 `null`이다 | 400 `DEFAULT_VALIDATION_FAILED`. `error.data`에 `prescriptionId`와 사유가 있다 |

## API
요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id, `{petId}`는 반려동물의 id다. 종료한 처방은 `/prescriptions`가 아닌 `/ended-prescriptions`의 자원이다. 경로의 모양은 별로 보내기(`docs/spec/109-pet-send-to-star.md`의 `/star-pets`)와 같다.

```
Authorization: Bearer 액세스 토큰
```

### 처방 종료
`POST /v1/families/{familyId}/pets/{petId}/ended-prescriptions`

요청. `prescriptionId`는 필수이고, 그 반려동물의 진행 중인 처방의 id다.

```json
{
  "prescriptionId": "10"
}
```

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": null,
  "error": null
}
```

### 오류 코드
새 오류 코드는 없다. `DEFAULT_VALIDATION_FAILED`(400), `DEFAULT_MALFORMED_REQUEST`(400), `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_NOT_FOUND`(404)를 쓴다.

## 데이터 변경
마이그레이션 버전은 `V202612132004`다. `prescription` 테이블에 컬럼 둘을 더한다.

| 컬럼 | 값 | 내용 |
|---|---|---|
| `progress_status` | `ACTIVE`나 `ENDED`. 비어 있지 않다 | 처방의 상태. 이미 있는 행은 `ACTIVE`로 채운다 |
| `ended_at` | 시각. 비어 있는 경우가 있다 | 종료한 시각. 종료하면 그때의 시각을 넣는다 |
