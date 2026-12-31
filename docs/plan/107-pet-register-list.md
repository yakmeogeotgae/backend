# Plan: 반려동물 등록과 목록 보기

- 상태: 승인
- spec: `docs/spec/107-pet-register-list.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 반려동물 이름 값 객체 `PetName` (pet의 도메인 계층) | R-PET-3: AC-2, AC-3(0자, 공백만, 1자, 30자, 31자), AC-3(받지 않는 문자의 조건마다) |
| 2 | 반려동물 등록 (`Pet.register`, `PetType`, `PetIcon`)과 마이그레이션 `V202612050720` | AC-1(가족, 종류, 이름, 아이콘을 가진다) |
| 3 | 반려동물 등록과 목록 (구현·응용·인프라 계층) | AC-1(가족장과 가족장이 아닌 구성원, DB에 남은 값), AC-5(같은 이름, 대소문자만 다른 이름), AC-6, AC-7, AC-8, AC-9(구성원이 아닌 회원, 없는 가족, 삭제된 가족. 등록과 목록 각각) |
| 4 | 반려동물 API (pet의 표현 계층)와 오류 코드 `PET_NAME_DUPLICATED` | AC-1(경로, 상태, 값의 전달, 응답의 모양), AC-3(31자의 거절과 어긋난 필드의 이름), AC-4(`type`과 `icon`의 준비되지 않은 값. 없음과 `null`은 Validation 애너테이션만으로 거절해 확인하지 않는다), AC-5(409의 응답 모양), AC-7(목록의 응답 모양), AC-8(빈 목록의 응답 모양) |
| 5 | E2E | 가입으로 받은 토큰으로 가족을 만들고, 빈 목록을 보고, 반려동물 둘을 등록하면 목록에 둘 다 보인다 (AC-1, AC-7, AC-8) |

## 구조
- `POST /v1/families/{familyId}/pets`: `PetController.registerPet` → `PetService.registerPet` → `FamilyReader.findAsMember` → `PetManager.register`. 컨트롤러는 인증한 회원의 ID를 `@AuthMember`로 받는다.
- `GET /v1/families/{familyId}/pets`: `PetController.findPets` → `PetService.findPets` → `FamilyReader.findAsMember` → `PetReader.findByFamily`.
- `PetService`는 `FamilyReader`(구성원 확인, ADR-0016), `PetManager`(등록), `PetReader`(조회)에 의존한다.
- `PetManager.register`는 `PetName`을 만들고, 같은 가족에 대소문자를 무시하고 같은 이름이 있으면 `PET_NAME_DUPLICATED`로 거절한 뒤, `Pet.register`를 불러 저장한다. 저장이 하나라 트랜잭션을 열지 않는다.
- 반려동물 애그리거트: `Pet`이 가족의 ID, `PetType`, `PetName`, `PetIcon`을 가진다. 가족과 JPA 연관관계를 두지 않는다.
- 입력 DTO는 `NewPet`(`pet.application.dto`) 하나다. 경로의 가족 ID와 본문의 종류, 이름, 아이콘을 담는다.
- 요청 DTO는 `PetRegisterRequest`다. 이름 형식 검사는 `@NameFormat`(`subject` "반려동물 이름", `max` 30)이다.
- 응답 DTO는 `PetResponse`(id, 종류, 이름, 아이콘) 하나다. 등록은 하나를, 목록은 배열을 돌려준다. 서비스는 `Pet` 엔티티를 돌려준다.
- 대소문자를 무시한 이름 비교는 `PetRepository`의 쿼리가 `lower`로 한다. 상태는 인자로 넘긴다.
