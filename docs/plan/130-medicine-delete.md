# Plan: 약 삭제

- 상태: 승인
- spec: `docs/spec/130-medicine-delete.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | #129의 병합을 확인하고 기본 브랜치를 rebase한다. domain의 약 삭제 행위를 #129가 바꾼 약의 표에 맞춘다 | |
| 2 | 약의 삭제 규칙 | AC-1, AC-3 |
| 3 | 약의 삭제(조회, 처방 확인, 삭제)와 오류 문구 | AC-1, AC-2, AC-3, AC-6, AC-7 |
| 4 | 서비스의 약 삭제 (가족장 확인) | AC-4, AC-5 |
| 5 | 삭제 API와 API 문서 | AC-1 |

## 구조
- `MedicineController.deleteMedicine` → `MedicineService.deleteMedicine(memberId, familyId, medicineId)`. 응답은 `ApiResponse<Void>`다. 새 DTO는 없다.
- `MedicineService.deleteMedicine`의 호출 순서: `FamilyReader.findForLeader(familyId, memberId)` → `MedicineManager.delete(family.getId(), medicineId)` → 로그.
- `MedicineManager.delete`(`@Transactional`): `MedicineReader.findInFamily` → `PrescriptionReader.existsByMedicine`(#129) → `Medicine.delete(prescribed, now)`.
- `Medicine.delete(boolean prescribed, LocalDateTime now)`: 처방한 적이 있으면 `MEDICINE_ALREADY_PRESCRIBED`로 거절하고, 아니면 `BaseEntity.delete(now)`를 부른다.
