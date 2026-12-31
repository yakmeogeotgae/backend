# Plan: 처방 삭제

- 상태: 승인
- spec: `docs/spec/128-prescription-delete.md`

구성원 확인의 거절은 `FamilyReaderTest`가, 반려동물 하나의 조회의 거절은 `PetReaderTest`가 확인한다. 이 티켓은 같은 판단을 다시 확인하지 않고, 그 테스트의 `@Covers`에 `128:AC-3`과 `128:AC-4`를 더한다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 반려동물의 처방 하나의 조회 `PrescriptionReader.findOfPet` | 그 반려동물의 처방을 찾는다. AC-5(없는 처방, 삭제한 처방, 다른 반려동물의 처방을 리소스를 찾을 수 없다고 거절한다) |
| 2 | 처방 삭제의 저장 `PrescriptionManager.delete` | AC-1(처방과 그 처방의 복용 시각이 삭제 상태로 저장된다), AC-2(삭제한 처방과 같은 약을 같은 반려동물에게 다시 건다) |
| 3 | 처방 삭제 (응용 계층) | AC-1(가족장과 가족장이 아닌 구성원), AC-3(`FamilyReaderTest`의 구성원 확인 테스트에 표시를 더한다), AC-4(`PetReaderTest`의 반려동물 하나의 조회 거절 테스트에 표시를 더한다) |
| 4 | 처방 삭제 API (medication의 표현 계층) | AC-1(경로, 상태 200, 값의 전달, 응답의 모양) |
| 5 | E2E. 가족의 여정에 단계를 더한다 | 처방을 삭제한 뒤 같은 약을 같은 반려동물에게 다시 걸면 201이다 (AC-1, AC-2) |

## 구조
- `DELETE /v1/families/{familyId}/pets/{petId}/prescriptions/{prescriptionId}`: `PrescriptionController.deletePrescription` → `PrescriptionService.deletePrescription(memberId, familyId, petId, prescriptionId)` → `FamilyReader.findAsMember` → `PetReader.findInFamily` → `PrescriptionManager.delete(petId, prescriptionId)`.
- `PrescriptionService`의 의존은 늘지 않는다. `PrescriptionManager`는 `PrescriptionReader`에 의존한다. `PrescriptionReader`는 `PrescriptionRepository`에 의존한다.
- `PrescriptionReader.findOfPet(petId, prescriptionId)`는 그 반려동물의 삭제되지 않은 처방을 찾고, 없으면 `DEFAULT_NOT_FOUND`로 거절한다. 상태는 쿼리의 인자로 넘긴다.
- `PrescriptionManager.delete`는 처방을 찾고, 지금 시각 하나로 처방과 그 처방의 삭제되지 않은 복용 시각을 모두 `delete(now)`(`BaseEntity`)한다.
- 트랜잭션: `PrescriptionManager.delete`가 `@Transactional`이다. 서비스는 열지 않는다. 잠금은 두지 않는다.
- 입력 DTO는 없다. 서비스가 받는 값은 식별자뿐이다. 응답에는 데이터가 없다.
- 마이그레이션은 없다.
