# Plan: 반려동물의 처방 목록 보기

- 상태: 승인
- spec: `docs/spec/124-prescription-list.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 처방 응답에 상태, 약 이름, 단위 넣기 | AC-6 |
| 2 | 반려동물의 처방과 복용 시각 조회 | AC-1, AC-2, AC-3 |
| 3 | 처방 목록 API와 API 문서 | AC-1, AC-3, AC-4, AC-5 |
| 4 | 삭제한 약을 가리키는 처방의 목록과 수정 | AC-7 |

## 구조
- `PrescriptionController.findPrescriptions` → `PrescriptionService.findPrescriptions`
- 서비스의 호출 순서:
  1. `FamilyReader.findAsMember`
  2. `PetReader.findInFamily`
  3. `PrescriptionReader.findByPet`: 반려동물의 삭제하지 않은 처방
  4. `PrescriptionReader.findDoseTimesByPrescription`: 처방 id 여럿의 복용 시각을 쿼리 한 번으로 읽어 처방 id마다 묶는다
  5. `MedicineReader.findPrescribed`: 처방의 약. 삭제한 약도 읽는다
- 처방 걸기는 이미 읽은 약을 응답에 쓴다. 수정은 `MedicineReader.findPrescribed`로 읽는다
- `PrescriptionWithDoseTimes`는 약을 함께 담고 이름을 `PrescriptionDetail`로 바꾼다. 목록의 처방, 약, 복용 시각은 이 DTO의 정적 팩토리가 잇는다
- 응답은 처방 걸기·수정과 같은 `PrescriptionResponse`의 목록이다.
- 입력 DTO는 없다.
- 트랜잭션은 열지 않는다.
