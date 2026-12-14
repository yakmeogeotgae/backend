# Plan: 복용 목록 보기

- 상태: 승인
- spec: `docs/spec/163-dose-list.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 복용의 상태 확인 (`Dose.progressStatusAt`, `DoseProgressStatus`) | AC-3, AC-4 |
| 2 | 반려동물, 처방, 복용의 조회 (`PetReader`, `PrescriptionReader`, `DoseReader`) | AC-2, AC-8, AC-10, AC-12 |
| 3 | 복용 목록 유스케이스 (`DoseService`) | AC-1, AC-2, AC-5~AC-13 |
| 4 | API와 API 문서 (`DoseController`) | AC-1, AC-11 |

## 구조
`medication`에 `DoseService`, `DoseController`, `DoseControllerDocs`를 둔다.

`DoseService.findDoses(memberId, familyId, findDose)`의 호출 순서:
1. `FamilyReader.findAsMember(familyId, memberId)`
2. `PetReader.findForRecords(familyId, petId)`: `petId`가 없으면 함께 있는 반려동물 모두, 있으면 그 반려동물 하나(별로 보낸 반려동물도)
3. `PrescriptionReader.findByPets(petIds)`: 종료한 처방도 있다
4. `DoseReader.findScheduledOn(prescriptionIds, date)`: 예정 시각, id 순
5. `MedicineReader.findPrescribed(medicineIds)`
6. `DoseDetail.of(doses, pets, prescriptions, medicines, now)`

- 날짜가 없으면 서비스가 오늘을 쓴다. 서비스는 현재 시각을 한 번만 읽는다.
- 입력 DTO: `FindDose(petId, date)`. 컨트롤러가 `@RequestParam`으로 받은 두 쿼리로 만든다.
- 응용 계층의 DTO: `DoseDetail(dose, pet, prescription, medicine, progressStatus)`
- 응답 DTO: `DoseResponse`
- 트랜잭션: 열지 않는다. 조회만 한다.
