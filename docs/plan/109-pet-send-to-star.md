# Plan: 반려동물 별로 보내기와 되돌리기

- 상태: 승인
- spec: `docs/spec/109-pet-send-to-star.md`

구성원 확인과 가족장 확인의 거절은 `FamilyReaderTest`가 확인한다. 이 티켓은 같은 판단을 다시 확인하지 않는다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 별로 보내기와 되돌리기 `Pet.sendToStar`, `Pet.bringBack`, 반려동물 상태 `PetLifeStatus` (pet의 도메인 계층) | AC-1(별로 보냄이 되고 받은 시각을 가진다. 등록한 반려동물은 함께 있음이다), AC-4(함께 있음이 되고 별로 보낸 시각이 없다) |
| 2 | 마이그레이션, 반려동물 상태별 조회 `PetReader` | AC-1(가족의 반려동물 조회에 별로 보낸 반려동물이 없다), AC-2(별로 보낸 반려동물 조회에 그 가족의 별로 보낸 반려동물만 있다. 함께 있는 반려동물, 삭제한 반려동물, 다른 가족의 반려동물은 없다), AC-7(반려동물 하나의 조회가 별로 보낸 반려동물을 리소스를 찾을 수 없다고 거절한다), AC-8, AC-9(별로 보낸 반려동물 하나의 조회가 별로 보내지 않은 반려동물, 없는 반려동물, 삭제한 반려동물, 다른 가족의 반려동물을 거절한다) |
| 3 | 별로 보내기와 되돌리기의 저장 `PetManager.sendToStar`, `bringBack` | AC-1(반려동물 상태와 별로 보낸 시각이 저장된다), AC-4(함께 있음과 빈 시각이 저장된다), AC-6(별로 보낸 반려동물과 같은 이름, 대소문자만 다른 이름의 등록과 수정을 거절한다), AC-7(별로 보낸 반려동물의 수정과 삭제를 거절하고 값이 바뀌지 않는다), AC-8(이미 별로 보낸 반려동물의 보내기를 거절하고 별로 보낸 시각이 그대로다. 별로 보내지 않은 반려동물의 되돌리기를 거절한다) |
| 4 | 별로 보내기, 별로 보낸 목록, 되돌리기 (응용 계층) | AC-1(평소 목록에 없고 별로 보낸 목록에 있다), AC-2(가족장과 가족장이 아닌 구성원), AC-3(빈 목록), AC-4(평소 목록에 있고 별로 보낸 목록에 없다), AC-5(가족장이 아닌 구성원의 보내기와 되돌리기를 거절하고 바뀌지 않는다), AC-9(구성원이 아닌 회원, 없는 가족, 삭제된 가족. `FamilyReaderTest`의 구성원 확인과 가족장 확인 테스트에 표시를 더한다) |
| 5 | 세 API, 요청 DTO (pet의 표현 계층) | AC-1, AC-2, AC-4(경로, 상태, 값의 전달, 응답의 모양). AC-10의 없음과 `null`은 Validation 애너테이션만으로 거절해 확인하지 않는다 |
| 6 | E2E. 가족의 여정에 단계를 더한다 | 반려동물을 별로 보내면 평소 목록에서 사라지고 별로 보낸 목록에 보인다. 되돌리면 평소 목록에 다시 보인다 (AC-1, AC-4) |

## 구조
- `POST /v1/families/{familyId}/star-pets`: `PetController.sendPetToStar` → `PetService.sendPetToStar(memberId, familyId, petId)` → `FamilyReader.findForLeader` → `PetManager.sendToStar(familyId, petId)`.
- `GET /v1/families/{familyId}/star-pets`: `PetController.findStarPets` → `PetService.findStarPets(memberId, familyId)` → `FamilyReader.findAsMember` → `PetReader.findInStarByFamily(familyId)`.
- `DELETE /v1/families/{familyId}/star-pets/{petId}`: `PetController.bringPetBack` → `PetService.bringPetBack(memberId, familyId, petId)` → `FamilyReader.findForLeader` → `PetManager.bringBack(familyId, petId)`.
- 컨트롤러와 서비스는 새로 만들지 않고 `PetController`, `PetControllerDocs`, `PetService`에 더한다. `PetService`의 의존은 늘지 않는다.
- `PetReader`의 `findInFamily(familyId, petId)`와 `findByFamily(familyId)`는 함께 있는 반려동물만 찾는다. 정보 수정과 삭제는 `findInFamily`를 그대로 써서 별로 보낸 반려동물을 `DEFAULT_NOT_FOUND`로 거절한다.
- `PetReader`에 `findInStar(familyId, petId)`와 `findInStarByFamily(familyId)`를 더한다. 그 가족의 삭제되지 않은, 별로 보낸 반려동물만 찾는다. `findInStar`는 없으면 `DEFAULT_NOT_FOUND`로 거절한다.
- `PetManager.sendToStar`는 `PetReader.findInFamily`로 찾아 지금 시각과 함께 `Pet.sendToStar(now)`에 넘기고 반려동물을 돌려준다. `PetManager.bringBack`은 `PetReader.findInStar`로 찾아 `Pet.bringBack()`을 부른다. 이미 별로 보낸 반려동물의 보내기와 별로 보내지 않은 반려동물의 되돌리기는 조회에서 거절되어, `Pet`은 지금 상태를 다시 검사하지 않는다.
- `Pet.register`는 반려동물 상태를 함께 있음으로 채운다.
- 이름이 겹치는지 보는 `PetRepository`의 두 쿼리는 바꾸지 않는다. 지금도 삭제되지 않은 반려동물을 모두 세어, 별로 보낸 반려동물의 이름도 센다.
- `PetRepository`의 조회는 삭제 상태와 반려동물 상태를 인자로 받는다.
- 트랜잭션: `PetManager.sendToStar`와 `bringBack`이 `@Transactional`이다. 서비스는 열지 않는다. 잠금은 두지 않는다.
- 요청 DTO는 `PetSendToStarRequest`(반려동물 id)다. 입력 DTO는 만들지 않고, 삭제처럼 가족 id와 반려동물 id를 그대로 넘긴다. 별로 보내기와 별로 보낸 목록의 응답 DTO는 기존 `PetResponse`이고, 되돌리기의 응답에는 데이터가 없다.
- 처방 끝내기, 복용 없애기, 알림 멈춤(PET-6)은 인터페이스를 미리 만들지 않고 `PetService.sendPetToStar`에 `// NOTE:` 주석으로 남긴다. 주석에는 더할 일과 그 일을 맡는 티켓(#6, #7, #8)을 적는다.
- 마이그레이션은 `V202612081327__add_pet_life_status.sql`이다.
