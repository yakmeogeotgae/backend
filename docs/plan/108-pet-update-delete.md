# Plan: 반려동물 정보 수정과 삭제

- 상태: 승인
- spec: `docs/spec/108-pet-update-delete.md`

이름의 규칙은 `PetNameTest`가, 구성원 확인과 가족장 확인의 거절은 `FamilyReaderTest`가 확인한다. 이 티켓은 같은 판단을 다시 확인하지 않는다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 정보 수정 `Pet.update` (pet의 도메인 계층) | AC-1(새 종류, 새 이름, 새 아이콘이 된다) |
| 2 | 반려동물 하나의 조회 `PetReader.findInFamily` | AC-8(없는 반려동물, 삭제한 반려동물, 다른 가족의 반려동물을 리소스를 찾을 수 없다고 거절한다) |
| 3 | 정보 수정과 삭제의 저장 `PetManager.update`, `delete` | AC-1(바꾼 값이 저장된다), AC-2(이름이 그대로여도 종류와 아이콘이 저장된다), AC-4(다른 반려동물과 같은 이름, 대소문자만 다른 이름을 거절하고 값이 바뀌지 않는다), AC-5(삭제 상태로 저장된다), AC-7(삭제한 반려동물의 이름으로 등록한다) |
| 4 | 정보 수정과 삭제 (응용 계층) | AC-1(가족장과 가족장이 아닌 구성원), AC-5(목록에 없다), AC-6(가족장이 아닌 구성원의 삭제를 거절하고 삭제되지 않는다), AC-8(구성원이 아닌 회원, 없는 가족, 삭제된 가족. `FamilyReaderTest`의 구성원 확인과 가족장 확인 테스트에 표시를 더한다) |
| 5 | 정보 수정과 삭제 API, 요청 DTO (pet의 표현 계층) | AC-1, AC-5(경로, 상태, 값의 전달, 응답의 모양), AC-3(31자의 거절과 어긋난 필드의 이름, `type`과 `icon`의 준비되지 않은 값, 요청 DTO의 이름 검증이 도메인과 같다. 없음과 `null`은 Validation 애너테이션만으로 거절해 확인하지 않는다) |
| 6 | E2E. 가족의 여정에 단계를 더한다 | 반려동물의 정보를 수정하면 목록에 바뀐 값이 보인다. 삭제하면 목록에서 사라진다 (AC-1, AC-5) |

## 구조
- `PATCH /v1/families/{familyId}/pets/{petId}`: `PetController.updatePet` → `PetService.updatePet(memberId, UpdatePet)` → `FamilyReader.findAsMember` → `PetManager.update(familyId, petId, type, name, icon)`.
- `DELETE /v1/families/{familyId}/pets/{petId}`: `PetController.deletePet` → `PetService.deletePet(memberId, familyId, petId)` → `FamilyReader.findForLeader` → `PetManager.delete(familyId, petId)`.
- `PetService`의 의존은 늘지 않는다. `PetManager`는 `PetReader`에 의존한다.
- `PetReader.findInFamily(familyId, petId)`는 그 가족의 삭제되지 않은 반려동물을 찾고, 없으면 `DEFAULT_NOT_FOUND`로 거절한다.
- `PetManager.update`는 반려동물을 찾아 `PetName`을 만들고, 같은 가족의 다른 반려동물에 대소문자를 무시하고 같은 이름이 있으면 `PET_NAME_DUPLICATED`로 거절한 뒤, `Pet.update(type, name, icon)`에 넘긴다. 자기 자신은 비교에서 뺀다.
- `PetManager.delete`는 반려동물을 찾아 지금 시각과 함께 `Pet.delete(now)`(`BaseEntity`)에 넘긴다.
- 자기 자신을 뺀 이름 비교는 `PetRepository`의 쿼리가 한다. 상태는 인자로 넘긴다.
- 트랜잭션: `PetManager.update`와 `delete`가 `@Transactional`이다. 서비스는 열지 않는다. 잠금은 두지 않는다.
- 입력 DTO는 `UpdatePet`(가족 ID, 반려동물 ID, 종류, 이름, 아이콘)이다. 요청 DTO는 `PetUpdateRequest`이고, 검증은 `PetRegisterRequest`와 같다. 수정의 응답 DTO는 기존 `PetResponse`이고, 삭제의 응답에는 데이터가 없다.
- 마이그레이션은 없다.
