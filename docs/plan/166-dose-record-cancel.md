# Plan: 복용 기록 취소

- 상태: 승인
- spec: `docs/spec/166-dose-record-cancel.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 기록의 취소 (`Dose.cancelRecord`, `DoseRecord.cancel`) | AC-1, AC-4, AC-5 |
| 2 | 기록의 조회 (`DoseReader.findRecord`) | AC-6 |
| 3 | 취소 유스케이스 (`DoseManager.cancelRecord`, `DoseService.cancelDoseRecord`) | AC-1~AC-8 |
| 4 | 누른 사람의 회원 id (`DoseRecordSummary.Recorder`) | AC-9 |
| 5 | API와 API 문서 (`DoseController`, `DoseControllerDocs`, `DoseRecordResponse`) | AC-1, AC-2, AC-3, AC-9 |

## 구조
`medication`의 `DoseService`, `DoseController`, `DoseControllerDocs`, `DoseReader`, `DoseManager`에 더한다.

`DoseService.cancelDoseRecord(memberId, familyId, doseId)`의 호출 순서:
1. `FamilyReader.findAsMember(familyId, memberId)`
2. `DoseManager.cancelRecord(familyId, doseId, memberId, now)`가 아래를 차례로 한다.
   1. `DoseReader.findToChangeRecord(familyId, doseId)`: 기록과 같이 복용을 쓰기 잠금으로 읽는다
   2. `DoseReader.findRecord(doseId)`: 그 복용의 기록. 없으면 `DEFAULT_NOT_FOUND`
   3. `Dose.cancelRecord`: 예정한 날이 지났으면 `DOSE_RECORD_CLOSED`를 던진다. 그 뒤 `DoseRecord.cancel`이 남긴 회원이 아니면 `DEFAULT_FORBIDDEN`을 던지고, 맞으면 기록을 삭제 상태로 바꾼다

- 입력 DTO: 없음. 경로의 식별자와 요청한 회원의 id만 받는다.
- 응답: `ApiResponse<Void>`. 다른 삭제 API와 같다.
- `Recorder`에 `memberId`를 더한다. 탈퇴한 회원이면 비운다. `RecorderResponse`도 같다.
- 겹친 요청: 복용의 쓰기 잠금으로 같은 복용의 기록과 취소가 차례로 처리된다. 기록의 부분 유일 인덱스는 삭제 상태가 아닌 기록에만 걸려, 취소한 뒤에 다시 기록할 수 있다.
- 트랜잭션: `DoseManager.cancelRecord`에 선언한다. 잠금과 기록의 삭제가 같은 트랜잭션이어야 한다.
- 현재 시각: 서비스가 한 번 읽어 `DoseManager.cancelRecord`에 넘긴다.
