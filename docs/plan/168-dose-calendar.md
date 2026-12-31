# Plan: 복용 달력 보기

- 상태: 승인
- spec: `docs/spec/168-dose-calendar.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 날짜의 표시 (`DoseMark`) | AC-3~AC-6 |
| 2 | 한 달의 복용과 기록의 종류 조회 (`DoseReader`) | AC-1, AC-13 |
| 3 | 복용 달력 유스케이스 (`DoseService`) | AC-1~AC-15 |
| 4 | API와 API 문서 (`DoseController`) | AC-1, AC-7 |

## 구조
`medication`의 `DoseService`, `DoseController`, `DoseControllerDocs`에 더한다.

`DoseService.findDoseMarks(memberId, familyId, findDoseMark)`의 호출 순서:
1. `FamilyReader.findAsMember(familyId, memberId)`
2. `PetReader.findForRecords(familyId, petId)`
3. `PrescriptionReader.findByPets(petIds)`
4. `DoseReader.findScheduledIn(prescriptionIds, month)`
5. `DoseReader.findRecordTypes(doseIds)`
6. `DailyDoseMark.of(doses, recordTypes, now)`: 날짜별로 복용의 상태를 모아 `DoseMark`에 넘기고, 표시가 있는 날만 날짜 순으로 남긴다

- 달이 없으면 서비스가 이번 달을 쓴다. 서비스는 현재 시각을 한 번만 읽는다.
- 도메인: enum `DoseMark`(`MISSED`, `COMPLETED`). 복용의 상태 목록을 받아 표시를 정한다. 표시가 없으면 빈 `Optional`이다.
- 입력 DTO: `FindDoseMark(petId, month)`. 컨트롤러가 `@RequestParam`으로 받은 두 쿼리로 만든다.
- 응용 계층의 DTO: `DailyDoseMark(date, mark)`
- 응답 DTO: `DoseMarkResponse`
- 트랜잭션: 열지 않는다. 조회만 한다.
