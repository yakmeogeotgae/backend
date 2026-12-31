# Plan: 약 등록

- 상태: 승인
- spec: `docs/spec/121-medicine-register.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 약 이름 값 객체 `MedicineName` (medication의 도메인 계층) | R-MED-2: AC-3(숫자와 기호), AC-4, AC-5(0자, 공백만, 1자, 30자, 31자, 줄바꿈, 탭) |
| 2 | 약 등록 (`Medicine.register`, `DoseUnit`)과 마이그레이션 `V202612081437` | R-MED-1, R-MED-4: AC-1(가족, 이름, 단위, 메모를 가진다), AC-2(메모 없음). R-MED-18: AC-6(200자, 201자) |
| 3 | 약 등록 (구현·응용·인프라 계층) | AC-1(가족장과 가족장이 아닌 구성원, DB에 남은 값), AC-8(같은 이름, 대소문자만 다른 이름, 공백을 정리하면 같은 이름), AC-9, AC-10(구성원이 아닌 회원. 확인 단계가 걸려 있는 것 하나) |
| 4 | 약 API (medication의 표현 계층)와 오류 코드 `MEDICINE_NAME_DUPLICATED` | AC-1(경로, 상태, 값의 전달, 응답의 모양), AC-2(응답에 `memo`가 없다), AC-7(`unit`의 정하지 않은 값. 없음과 `null`은 Validation 애너테이션만으로 거절해 확인하지 않는다), AC-8(409의 응답 모양) |
| 5 | E2E | `FamilyJourneyE2ETest`의 첫 여정에 약을 등록하는 단계를 더한다 (AC-1) |

AC-10의 없는 가족과 삭제된 가족은 `FamilyReader.findAsMember`가 구성원이 아닌 회원과 같은 판단으로 거절해, 3의 사례 하나가 모두를 확인한다.

## 구조
- `POST /v1/families/{familyId}/medicines`: `MedicineController.registerMedicine` → `MedicineService.registerMedicine` → `FamilyReader.findAsMember` → `MedicineManager.register`. 컨트롤러는 인증한 회원의 ID를 `@AuthMember`로 받는다.
- `MedicineService`는 `FamilyReader`(구성원 확인, ADR-0018), `MedicineManager`(등록)에 의존한다. 서비스는 `Medicine` 엔티티를 돌려준다.
- `MedicineManager.register(familyId, newMedicine)`는 `MedicineName`을 만들고, 같은 가족에 대소문자를 무시하고 같은 이름이 있으면 `MEDICINE_NAME_DUPLICATED`로 거절한 뒤, `Medicine.register`를 불러 저장한다. 저장이 하나라 트랜잭션을 열지 않는다.
- 약 애그리거트: `Medicine`이 가족의 ID, `MedicineName`, `DoseUnit`, 메모를 가진다. 메모의 길이는 `Medicine`이 검사한다. 가족과 JPA 연관관계를 두지 않는다.
- 입력 DTO는 `NewMedicine`(`medication.input`) 하나다. 본문의 이름, 단위, 메모를 담는다. 값이 3개라 서비스는 그대로 넘긴다.
- 요청 DTO는 `MedicineRegisterRequest`다. `name`과 `unit`의 필수 여부와 타입만 검사한다(#134). 이름과 메모의 규칙은 `MedicineName`과 `Medicine`이 검사하고, 어긴 요청은 그 필드의 이름으로 거절된다.
- 응답 DTO는 `MedicineResponse`(id, 이름, 단위, 메모) 하나다.
- 대소문자를 무시한 이름 비교는 `MedicineRepository`의 쿼리가 `lower`로 한다. 상태는 인자로 넘긴다.
