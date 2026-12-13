# Plan: 약 목록 보기

- 상태: 승인
- spec: `docs/spec/122-medicine-list.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 가족의 약 조회 (구현·인프라 계층) | R-MED-1: AC-1(그 가족의 약만 모두 찾는다) |
| 2 | 약 목록 보기 (응용 계층) | AC-3(구성원이 아닌 회원. 확인 단계가 걸려 있는 것 하나) |
| 3 | 약 목록 API (표현 계층) | AC-1(경로, 상태, 값의 전달, 응답의 모양, 메모가 없는 약에는 `memo`가 없다), AC-2(빈 목록의 응답) |
| 4 | E2E | `FamilyJourneyE2ETest`에서 약을 등록하는 단계 뒤에 약 목록을 보는 단계를 더한다 (AC-1) |

AC-3의 없는 가족과 삭제된 가족은 `FamilyReader.findAsMember`가 구성원이 아닌 회원과 같은 판단으로 거절해, 2의 사례 하나가 모두를 확인한다.

## 구조
- `GET /v1/families/{familyId}/medicines`: `MedicineController.findMedicines` → `MedicineService.findMedicines` → `FamilyReader.findAsMember` → `MedicineReader.findByFamily`.
- `MedicineService`는 `FamilyReader`(구성원 확인, ADR-0018), `MedicineReader`(조회)에 의존한다. 서비스는 `Medicine` 엔티티의 목록을 돌려준다.
- `MedicineRepository`에 가족과 상태로 약을 찾는 조회를 더한다.
- 입력 DTO는 없다. 응답 DTO는 이미 있는 `MedicineResponse`의 목록이다.
- 트랜잭션을 열지 않는다.
