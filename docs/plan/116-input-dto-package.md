# Plan: 입력 DTO를 계층 밖 패키지로 이동

- 상태: 승인
- spec: `docs/spec/116-input-dto-package.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `ArchitectureTest`에 `input` 패키지의 규칙 둘을 더한다. `callAnotherApplicationClass`의 주석에서 "입력 DTO"를 "응용 계층의 DTO"로 고친다 | AC-2, AC-3. 규칙은 검사 자체라 테스트를 따로 두지 않는다. 계층마다 어기는 클래스를 잠깐 두어 실패를 실행으로 확인하고 지운다 |
| 2 | 입력 DTO 15개를 `{도메인}/input`으로 옮기고 `src/main`과 `src/test`의 import를 고친다 | AC-4. 지금의 테스트가 기대값의 변경 없이 통과한다 |
| 3 | `NewPet`과 `UpdatePet`에서 `familyId`를 뺀다. 요청 DTO의 변환 메서드, `PetController`, `PetService`, `PetManager`를 "구조"대로 고친다. NOTE 주석을 지운다 | AC-5, AC-6, AC-8. `PetControllerTest`의 넘기는 값, `PetServiceTest`, `PetManagerTest`를 새 시그니처로 고친다. 요청, 응답, 저장한 값의 기대값은 그대로다 |
| 4 | `MemberService`의 가입과 `MemberManager.newMember`를 "구조"대로 고친다 | AC-6, AC-8. `MemberManager.newMember`를 부르는 테스트를 새 시그니처로 고친다. `MemberServiceTest`와 `MemberControllerTest`의 요청, 응답, 저장한 값의 기대값은 그대로다 |
| 5 | `./gradlew build`를 실행한다 | AC-1. AC-7은 승인 ①의 문서 변경으로 확인한다 |

## 구조
새 클래스는 없다. 트랜잭션을 여는 곳은 그대로다.

구조 검사의 규칙:
- `input` 패키지는 표현, 응용, 구현, 인프라, 외부 연동 계층과 `shared`를 참조하지 않는다
- 도메인, 인프라, 외부 연동 계층은 `input` 패키지를 참조하지 않는다

입력 DTO:
- `NewPet(type, name, icon)`
- `UpdatePet(petId, type, name, icon)`

반려동물 등록:
- `PetController`: `petService.registerPet(memberId, familyId, request.toNewPet())`
- `PetService.registerPet(memberId, familyId, newPet)`: `familyReader.findAsMember(familyId, memberId)` → `petManager.register(family.getId(), newPet)`
- `PetManager.register(Long familyId, NewPet newPet)`

반려동물 정보 수정:
- `PetController`: `petService.updatePet(memberId, familyId, request.toUpdatePet(petId))`
- `PetService.updatePet(memberId, familyId, updatePet)`: `familyReader.findAsMember(familyId, memberId)` → `petManager.update(family.getId(), updatePet)`
- `PetManager.update(Long familyId, UpdatePet updatePet)`. `@Transactional`은 그대로다

가입:
- `MemberService.signUp(consent, social, profile)`: `memberManager.newMember(profile, consent)` → 소셜 토큰 확인 → `signUpManager.signUp(newMember, identity)`. 순서는 그대로다
- `MemberManager.newMember(NewMemberProfile profile, NewSignUpConsent consent)`
