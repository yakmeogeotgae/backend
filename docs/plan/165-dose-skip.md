# Plan: 복용 건너뛰기

- 상태: 승인
- spec: `docs/spec/165-dose-skip.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 사유의 컬럼과 기록 (마이그레이션, `DoseRecordType.SKIPPED`, `DoseRecord.reason`) | AC-2, AC-3 |
| 2 | 건너뛰기의 기간 (`Dose.record`) | AC-1, AC-4 |
| 3 | 건너뜀의 상태 (`Dose.progressStatusAt`, `DoseProgressStatus`) | AC-7 |
| 4 | 건너뛰기 유스케이스 (`NewDoseRecord`, `DoseManager.record`, `DoseRecordSummary`) | AC-1, AC-2, AC-5, AC-6, AC-8 |
| 5 | API와 API 문서 (`DoseController.skipDose`, `DoseControllerDocs`, `DoseSkipRequest`, `DoseRecordCreateRequest`, `DoseRecordResponse`) | AC-1, AC-3, AC-6, AC-7, AC-9 |

## 구조
`medication`의 `DoseController`, `DoseControllerDocs`에 건너뛰기를 더한다. 서비스와 구현 계층의 흐름은 먹임 기록(`docs/plan/164-dose-give.md`)을 그대로 쓴다.

`DoseController.skipDose(memberId, familyId, doseId, DoseSkipRequest)`는 `DoseService.recordDose(memberId, familyId, doseId, newDoseRecord)`를 부른다. 서비스의 `recordDose`는 기록의 종류와 관계없이 기록을 남기는 일이라, 건너뛰기를 위한 서비스 메서드를 따로 만들지 않는다. 호출 순서와 쓰기 잠금, 트랜잭션은 먹임 기록과 같다.

1. `FamilyReader.findAsMember(familyId, memberId)`
2. `DoseReader.findForRecord(familyId, doseId)`
3. `DoseManager.record(dose, memberId, type, reason, now)`: `Dose.record`가 기간을 검사하고 기록을 만든다. 기록이 이미 있으면 `DOSE_ALREADY_RECORDED`와 먼저 한 기록을 던진다
4. `DoseReader.findRecordSummary(doseId)`

- 기간: `Dose.record`가 종류로 여는 때를 고른다. 먹임은 예정 시각 1시간 전(예정한 날의 0시보다 이르면 0시)이고, 건너뛰기는 예정한 날의 0시다. 마감은 둘 다 예정한 날의 다음 날 0시다.
- 사유: `DoseRecord`가 만들 때 200자를 넘는 사유를 `CustomException.validation("reason", ...)`으로 거절한다. 길이는 `Medicine`의 메모처럼 코드 포인트로 센다.
- 상태: `Dose.progressStatusAt`은 기록의 종류가 `SKIPPED`이면 `SKIPPED`다.
- 입력 DTO: `NewDoseRecord(type, reason)`. 먹임 요청은 `reason` 없이, 건너뛰기 요청은 `SKIPPED`와 사유로 만든다. 서비스는 값 둘을 꺼내 `DoseManager.record`에 넘긴다.
- 요청 DTO: `DoseSkipRequest(reason)`. 먹임의 `DoseRecordCreateRequest`는 `type`을 요청 DTO 안의 enum(`GIVEN` 하나)으로 받는다. 도메인의 `DoseRecordType`에 `SKIPPED`가 생겨도 먹임 경로가 `SKIPPED`를 400으로 거절하게 하기 위해서다.
- 구현 계층의 DTO: `DoseRecordSummary`에 `reason`을 더한다. 응답 DTO: `DoseRecordResponse`에 `reason`을 더한다. 건너뛰기 응답, 먹임 응답, 목록의 `record`, `DOSE_ALREADY_RECORDED`의 `error.data`가 같은 모양을 쓴다.
