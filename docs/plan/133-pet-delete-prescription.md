# Plan: 반려동물을 삭제할 때 처방 함께 삭제

- 상태: 승인
- spec: `docs/spec/133-pet-delete-prescription.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 반려동물 삭제의 이벤트 발행과 처방 삭제. `PetManager.delete`를 불러 확인한다 (`PrescriptionManagerTest`) | AC-1(처방과 그 처방의 복용 시각이 삭제 상태로 저장된다. 반려동물의 삭제 상태는 `PetManagerTest`의 삭제 테스트에 표시를 더한다), AC-2 |
| 2 | 반려동물 삭제의 API 문서에 처방도 삭제한다고 적기 | |

## 구조
- `DELETE /v1/families/{familyId}/pets/{petId}`: `PetController.deletePet` → `PetService.deletePet` → `FamilyReader.findForLeader` → `PetManager.delete`. 컨트롤러와 서비스는 바뀌지 않는다.
- 이벤트: `pet/domain`의 record `PetDeleted(petId)`. `PetManager.delete`가 반려동물을 삭제한 뒤 `ApplicationEventPublisher`로 발행한다.
- 받는 곳: `PrescriptionManager.deleteAllOfPet(PetDeleted)`에 `@EventListener`를 붙인다. 그 반려동물의 삭제되지 않은 처방과 그 복용 시각을 찾아, 지금 시각 하나로 모두 `delete(now)`(`BaseEntity`)한다. 상태는 쿼리의 인자로 넘긴다.
- 트랜잭션: `PetManager.delete`의 트랜잭션에서 동기로 처리한다. `deleteAllOfPet`에도 `@Transactional`을 선언한다. `@TransactionalEventListener`와 `@Async`는 쓰지 않는다.
- 입력 DTO와 응답 DTO는 바뀌지 않는다. 마이그레이션은 없다.
