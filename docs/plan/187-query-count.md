# Plan: 조회 쿼리 수 감소

- 상태: 승인
- spec: `docs/spec/187-query-count.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 바꾸기 전에 "줄이는 조회"의 쿼리 수를 잰다. 재는 코드는 커밋하지 않는다 | AC-8의 "전" |
| 2 | `FamilyReader.findAsMember`를 가족과 구성원을 조인하는 쿼리 하나로 바꾼다 | AC-8. 구성원의 성공과 구성원이 아닌 회원의 거절을 확인하는 지금의 `FamilyReaderTest`가 그대로 통과한다 |
| 3 | `FamilyReader`에 `findMembers`와 `findBannedMembers`를 만들고 서비스가 쓰게 한다. `findMemberIds`, `findBannedMemberIds`, `MemberReader.findAll`과 쓰는 곳이 없는 저장소 메서드를 삭제한다 | AC-2, AC-3, AC-8. ID만 확인하던 `FamilyReaderTest`의 테스트 둘을 회원을 확인하게 바꾼다. 구성원 목록의 테스트에는 내보낸 회원을 더한다. `MemberReaderTest`의 `findAll` 테스트는 메서드와 함께 지우고, 탈퇴한 회원을 거르는 확인을 `findBannedMembers`의 테스트로 옮긴다 |
| 4 | 복용 기록에서 앞의 기록을 한 번만 읽고, 저장한 기록으로 응답을 만든다. `existsRecord`와 쓰는 곳이 없는 저장소 메서드를 삭제한다 | AC-4, AC-5, AC-8. 지금의 테스트가 기대값의 변경 없이 통과한다 |
| 5 | `PrescriptionManager.endAllOfPet`이 처방을 한 번만 읽고 진행 중인 처방만 종료한다 | AC-6, AC-8. `Prescription`의 진행 중인지 묻는 메서드를 단위 테스트로 확인하고, 지금의 `PrescriptionManagerTest`가 그대로 통과한다 |
| 6 | `FamilyManager.leaveAll`이 여러 가족의 구성원을 한 번에 읽어 가족별로 나눈다 | AC-7, AC-8. 가족 넷에 속한 회원의 탈퇴를 확인하는 지금의 `FamilyManagerTest`가 그대로 통과한다 |
| 7 | 쿼리 수를 다시 재고 `./gradlew build`를 실행한다 | AC-1, AC-8의 "후" |

## 구조
새 클래스, 입력 DTO, 응답 DTO는 없다. 트랜잭션을 여는 곳은 그대로다.

- 구성원 목록: `FamilyService.findMembers` → `familyReader.findAsMember` → `familyReader.findMembers(familyId)`. 결과는 `FamilyWithMembers`다
- 내보낸 사람 목록: `FamilyService.findBannedMembers` → `familyReader.findForLeader` → `familyReader.findBannedMembers(familyId)`
- `FamilyService`는 `MemberReader`에 의존하지 않는다. 조인하는 쿼리는 `FamilyMemberRepository`에 있고 `Member`를 돌려준다
- 복용 기록: `DoseService.recordDose`(`@Transactional`) → `familyReader.findAsMember` → `doseReader.findToChangeRecord` → `doseManager.record` → `doseReader.findRecordSummary(doseRecord)`
  - `doseManager.record`는 저장한 `DoseRecord`를 돌려준다. 앞의 기록은 `doseReader.findPreviousRecord(doseId)`가 `Optional`로 찾는다
  - `findRecordSummary`는 ID가 아니라 기록을 받아 누른 사람만 읽는다
- 별로 보내기: `PrescriptionManager.endAllOfPet`이 삭제되지 않은 처방을 모두 읽고, `Prescription.isInProgress()`인 것만 종료한 뒤 모든 처방의 ID를 `doseManager.deletePending`에 넘긴다
