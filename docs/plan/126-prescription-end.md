# Plan: 처방 종료

- 상태: 승인
- spec: `docs/spec/126-prescription-end.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 처방의 상태와 종료 (`Prescription.end`), 마이그레이션 `V202612132004` | AC-1(건 처방은 진행 중이고 종료한 시각이 없다. 종료하면 상태가 종료이고 받은 시각을 종료한 시각으로 가진다. 반복 일정, 시작일, 끝나는 날은 그대로다) |
| 2 | 진행 중인 처방 찾기 `PrescriptionReader.findActive` (구현·인프라 계층) | AC-6(그 반려동물의 진행 중인 처방을 찾는다, 없는 처방, 삭제한 처방, 다른 반려동물의 처방). AC-3(종료한 처방) |
| 3 | 처방 종료 `PrescriptionManager.end`와 처방 걸기의 중복 검사 변경 | AC-1(DB에 남은 상태와 종료한 시각, 삭제 상태가 아니다, 복용 시각이 그대로다). AC-3(다시 종료하면 거절하고 종료한 시각이 그대로다). R-MED-6: AC-2(종료한 처방의 약을 다시 건다) |
| 4 | 처방 종료 (응용 계층) | AC-1(가족장과 가족장이 아닌 구성원), AC-4(구성원이 아닌 회원), AC-5(별로 보낸 반려동물). 셋은 확인 단계마다 걸려 있는 것 하나다 |
| 5 | 처방 종료 API (medication의 표현 계층) | AC-1(경로, 상태 200, 값의 전달, `data`가 `null`), AC-7(`prescriptionId` 없음과 `null`은 Validation 애너테이션만으로 거절해 하나만 확인한다) |
| 6 | E2E | `FamilyJourneyE2ETest`의 첫 여정에서 반려동물에게 건 처방을 종료하고 같은 약을 다시 거는 단계를 더한다 (AC-1, AC-2) |

AC-4의 없는 가족과 삭제된 가족은 `FamilyReader.findAsMember`가, AC-5의 없는 반려동물, 삭제된 반려동물, 다른 가족의 반려동물은 `PetReader.findInFamily`가 이미 확인한다. 4는 확인 단계가 걸려 있는지만 본다.

## 구조
- `POST /v1/families/{familyId}/pets/{petId}/ended-prescriptions`: `PrescriptionController.endPrescription` → `PrescriptionService.endPrescription` → `FamilyReader.findAsMember` → `PetReader.findInFamily` → `PrescriptionManager.end`. 컨트롤러는 인증한 회원의 ID를 `@AuthMember`로 받는다.
- `PrescriptionService.endPrescription(memberId, familyId, petId, prescriptionId)`는 값을 돌려주지 않는다. 별로 보낸 것 되돌리기(`PetService.bringPetBack`)와 같은 모양이다. 저장이 `PrescriptionManager.end` 하나라 서비스는 트랜잭션을 열지 않는다.
- `PrescriptionManager.end(petId, prescriptionId)`는 `PrescriptionReader.findActive`로 처방을 찾고, 현재 시각을 읽어 `Prescription.end`를 부른다. `@Transactional`을 선언해 변경 감지로 저장한다. `PetManager.sendToStar`와 같은 모양이다.
- `PrescriptionReader.findActive(petId, prescriptionId)`는 그 반려동물의 삭제되지 않은 진행 중인 처방을 찾고, 없으면 `DEFAULT_NOT_FOUND`로 거절한다.
- `PrescriptionManager.prescribe`의 중복 검사는 그 반려동물에게 같은 약의 삭제되지 않은 진행 중인 처방만 센다. 상태는 쿼리의 인자로 넘긴다.
- 처방 애그리거트: `Prescription`이 상태(enum `PrescriptionProgressStatus`: `ACTIVE`, `ENDED`)와 종료한 시각을 가진다. `prescribe`는 상태를 진행 중으로 둔다. `end(now)`는 상태를 종료로 바꾸고 받은 시각을 종료한 시각으로 둔다. 이미 종료했는지는 `findActive`가 거르므로 `end`에서 다시 검사하지 않는다(`Pet.sendToStar`와 같다).
- 입력 DTO는 없다. 본문의 값이 처방의 ID 하나라 컨트롤러가 그대로 넘긴다(`PetController.sendPetToStar`와 같다).
- 요청 DTO는 `PrescriptionEndRequest`(처방의 ID)다. 필수 여부만 검사한다.
- 응답 DTO는 없다. `ApiResponse`의 `data`는 `null`이다.
