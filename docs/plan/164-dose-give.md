# Plan: 복용 먹임 기록

- 상태: 승인
- spec: `docs/spec/164-dose-give.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 기록의 테이블과 엔티티 (마이그레이션, `DoseRecord`, `DoseRecordType`) | AC-7 |
| 2 | 복용의 기록 (`Dose.record`) | AC-1, AC-2, AC-4, AC-5 |
| 3 | 기록과 누른 사람의 조회 (`DoseReader`, `MemberReader`) | AC-9, AC-10, AC-11 |
| 4 | 먹임 기록 유스케이스 (`DoseManager`, `DoseService.recordDose`) | AC-1~AC-7, AC-10~AC-12 |
| 5 | 복용 목록의 기록 (`Dose.progressStatusAt`, `DoseService.findDoses`, `DoseDetail`, `DoseProgressStatus`) | AC-8, AC-9, AC-10 |
| 6 | API와 API 문서 (`DoseController`, `DoseControllerDocs`, `ErrorCode`) | AC-1, AC-6, AC-8, AC-13 |

## 구조
`medication`의 `DoseService`, `DoseController`, `DoseControllerDocs`, `DoseReader`, `DoseManager`에 더한다. `medication`은 `member`의 `MemberReader`를 부른다(ADR-0023).

`DoseService.recordDose(memberId, familyId, doseId, newDoseRecord)`의 호출 순서:
1. `FamilyReader.findAsMember(familyId, memberId)`
2. `DoseReader.findForRecord(familyId, doseId)`: 그 가족의 반려동물의 처방의 복용을 쓰기 잠금으로 읽는다. 처방이 종료됐거나 반려동물을 별로 보냈어도 찾는다
3. `DoseManager.record(dose, memberId, type, now)`: `Dose.record`가 기간을 검사하고 기록을 만든다. 그 복용에 기록이 이미 있으면 `DOSE_ALREADY_RECORDED`와 먼저 한 기록을 던진다. 없으면 저장한다
4. `DoseReader.findRecordSummary(doseId)`

`DoseService.findDoses`는 복용을 찾은 뒤 `DoseReader.findRecordSummaries(doseIds)`를 부르고, 그 결과를 `DoseDetail.of`에 넘긴다. 복용의 상태는 `Dose.progressStatusAt(now, recordType)`이 정한다. 기록의 종류가 `GIVEN`이면 `GIVEN`이고, 기록이 없으면 예정 시각에서 지난 시간이 정한다.

- 입력 DTO: `NewDoseRecord(type)`. `doseId`는 기록의 상위 자원이라 담지 않는다.
- 구현 계층의 DTO: `DoseRecordSummary(type, recorder, recordedAt)`, `Recorder(nickname, profileIcon)`. `Recorder`는 탈퇴한 회원이면 닉네임이 `탈퇴한 회원`이고 프로필 아이콘이 없다. `DOSE_ALREADY_RECORDED`의 `error.data`와 응답이 같은 값을 쓴다.
- 응용 계층의 DTO: `DoseDetail`에 기록(`DoseRecordSummary`)을 더한다.
- 요청 DTO: `DoseRecordCreateRequest(type)`. 응답 DTO: `DoseRecordResponse`, `DoseResponse`에 `record`를 더한다.
- 동시 기록: 복용의 행을 쓰기 잠금으로 읽어, 뒤의 요청은 앞의 기록을 본다. 부분 유일 인덱스는 잠금을 거치지 않은 저장을 막는다.
- 트랜잭션: `recordDose`에 선언한다. 잠금과 기록의 저장이 같은 트랜잭션이어야 한다. `findDoses`는 열지 않는다.
- 현재 시각: 서비스가 한 번 읽어 `DoseManager.record`에 넘긴다.
