# Plan: 약 수정

- 상태: 승인
- spec: `docs/spec/129-medicine-update.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 약의 수정 (`Medicine.update`): 메모의 길이, 처방한 적이 있는 약의 이름과 단위 | AC-2, AC-3, AC-4, AC-7 |
| 2 | 수정의 저장 (`MedicineManager.update`): 약 찾기, 이름 중복, 처방한 적 | AC-3, AC-4, AC-5, AC-6, AC-8, AC-9, AC-10 |
| 3 | 서비스, 컨트롤러, 요청 DTO, 오류 코드, API 문서 | AC-1, AC-2, AC-4, AC-7, AC-10 |

## 구조
- `MedicineService.updateMedicine(memberId, familyId, updateMedicine)`
  1. `familyReader.findAsMember(familyId, memberId)`
  2. `medicineManager.update(family.getId(), updateMedicine)`
- `MedicineManager.update` (`@Transactional`)
  1. `medicineReader.findInFamily(familyId, medicineId)`
  2. 약 이름 값 객체를 만들고, 같은 가족의 다른 약에 같은 이름이 있으면 거절한다
  3. `prescriptionReader.existsByMedicine(medicineId)`로 처방한 적을 확인한다
  4. `medicine.update(name, unit, memo, prescribed)`
- 입력 DTO: `UpdateMedicine(medicineId, name, unit, memo)`
- 요청 DTO `MedicineUpdateRequest`, 응답 DTO는 `MedicineResponse`를 쓴다
- 트랜잭션: `MedicineManager.update`
