# Plan: 반려동물을 별로 보낼 때 처방 종료

- 상태: 승인
- spec: `docs/spec/132-pet-send-to-star-prescription-end.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 별로 보내기의 이벤트 발행과 처방 종료. `PetManager.sendToStar`를 불러 확인한다 (`PrescriptionManagerTest`) | AC-1(처방의 상태와 종료한 시각이 저장되고, 종료한 시각은 별로 보낸 시각과 같다), AC-2, AC-3 |
| 2 | 되돌려도 처방이 종료 상태인지 `PetManager.bringBack`을 불러 확인한다 (`PrescriptionManagerTest`) | AC-4 |
| 3 | 별로 보내기 API 문서에 처방도 종료한다는 것과 형식이 틀린 요청의 400 응답 적기 | AC-5 |
| 4 | `PetService.sendPetToStar`의 NOTE에서 처방 부분 지우기 | |

## 구조
- `POST /v1/families/{familyId}/star-pets`: `PetController.sendPetToStar` → `PetService.sendPetToStar` → `FamilyReader.findForLeader` → `PetManager.sendToStar`. 컨트롤러와 서비스의 호출은 바뀌지 않는다.
- 이벤트: `pet/domain`의 record `PetSentToStar(petId, sentToStarAt)`. `PetManager.sendToStar`가 반려동물을 별로 보낸 뒤 `ApplicationEventPublisher`로 발행한다.
- 받는 곳: `PrescriptionManager.endAllOfPet(PetSentToStar)`에 `@EventListener`를 붙인다. 그 반려동물의 삭제되지 않은 진행 중인 처방을 찾아, 모두 `Prescription.end(sentToStarAt)`를 부른다. 상태는 쿼리의 인자로 넘긴다.
- 트랜잭션: `PetManager.sendToStar`의 트랜잭션에서 동기로 처리한다. `endAllOfPet`에도 `@Transactional`을 선언한다. `@TransactionalEventListener`와 `@Async`는 쓰지 않는다.
- 입력 DTO와 응답 DTO는 바뀌지 않는다. 마이그레이션은 없다.
