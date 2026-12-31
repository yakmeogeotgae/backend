# Plan: 복용과 처방의 클래스 분리

- 상태: 승인
- spec: `docs/spec/215-split-medication-classes.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `DoseRecordReader`를 만들고 `DoseReader`의 기록 조회를 옮긴다. `DoseManager`와 `PrescriptionManager`가 새 클래스를 쓴다 | AC-1. 옮긴 조회의 테스트가 기대값의 변경 없이 통과한다 |
| 2 | `DoseDetailReader`를 만들고 `DoseReader.findDetailsOn`의 조립을 옮긴다 | AC-1, AC-2. 복용 목록의 테스트가 기대값의 변경 없이 통과한다 |
| 3 | `DoseReader.findMarksIn`을 더하고 `DoseService.findDoseMarks`의 조립을 옮긴다. `findScheduledIn`은 비공개 메서드가 된다 | AC-2, AC-3. 한 달의 경계, 삭제한 복용, 종료한 처방, 삭제한 처방, 다른 반려동물을 날짜의 표시로 확인한다 |
| 4 | `FindDose.dateOrToday`와 `FindDoseMark.monthOrThisMonth`를 더하고 서비스의 기본값 채우기를 옮긴다 | AC-3, AC-4. 날짜와 달이 없는 서비스 테스트가 그대로 통과한다 |
| 5 | `DoseManager.record`가 복용을 찾아 잠그고 기록한 뒤 `DoseRecordSummary`를 돌려준다. `DoseService.recordDose`의 `@Transactional`을 지운다 | AC-3, AC-5. 동시 기록의 테스트가 그대로 통과한다. 기록, 거절, 알림의 테스트가 기대값의 변경 없이 통과한다 |
| 6 | `DoseManager.deleteAll`을 더하고 `PrescriptionManager`의 복용 삭제를 옮긴다 | AC-6. 처방과 반려동물의 삭제 테스트가 그대로 통과한다 |
| 7 | `PrescriptionCleaner`를 만들고 `PrescriptionManager`의 `endAllPastEndDate`, `endAllOfPet`, `deleteAllOfPet`을 옮긴다. `PrescriptionScheduler`가 새 클래스를 쓴다 | AC-1, AC-6. 옮긴 변경의 테스트가 기대값의 변경 없이 통과한다 |
| 8 | `./gradlew build`를 실행한다 | AC-7 |

새로 확인하는 동작은 없다. 테스트는 확인하는 클래스를 따라 옮기고, 지우거나 합치지 않는다.

### 옮기는 테스트
| 지금 | 옮길 곳 |
|---|---|
| `DoseReaderTest`의 그날의 복용 넷 | `DoseDetailReaderTest` |
| `DoseReaderTest`의 기록 찾기, 기록의 종류, 처방의 기록이 있는지 | `DoseRecordReaderTest` |
| `DoseReaderTest`의 한 달의 복용 둘 | 그대로 둔다. `findMarksIn`으로 부르고, 복용의 id 대신 표시가 있는 날짜로 확인한다. 둘째 테스트는 복용 넷의 날짜를 서로 다르게 둔다 |
| `DoseManagerTest`의 기록 | 그대로 둔다. 복용 대신 가족 id와 복용 id를 넘긴다 |
| `PrescriptionManagerTest`의 끝나는 날이 지난 처방, 별로 보내기, 반려동물 삭제 | `PrescriptionCleanerTest` |

## 구조
### 구현 계층
| 클래스 | 공개 메서드 | 의존 |
|---|---|---|
| `DoseReader` (6개) | `findScheduledOn`, `findMarksIn`, `findToChangeRecord`, `findGiven`, `findToRemind`, `findToNudge` | `DoseRepository`, `PrescriptionRepository`, `DoseRecordReader`, `MedicineReader`, `PetReader` |
| `DoseDetailReader` (1개, 새로 만듦) | `findOn` | `PrescriptionRepository`, `DoseReader`, `DoseRecordReader`, `MedicineReader` |
| `DoseRecordReader` (6개, 새로 만듦) | `find`, `findPrevious`, `findSummary`, `findSummaries`, `findTypes`, `existsByPrescriptions` | `DoseRecordRepository`, `MemberReader` |
| `DoseManager` (7개) | `scheduleToday`, `scheduleRestOfToday`, `record`, `cancelRecord`, `deleteRemaining`, `deletePending`, `deleteAll` | `DoseRepository`, `DoseRecordRepository`, `PrescriptionReader`, `DoseReader`, `DoseRecordReader`, `ApplicationEventPublisher` |
| `PrescriptionManager` (5개) | `prescribe`, `update`, `delete`, `end`, `reactivate` | `PrescriptionRepository`, `PrescriptionDoseTimeRepository`, `PrescriptionReader`, `MedicineReader`, `DoseRecordReader`, `DoseManager` |
| `PrescriptionCleaner` (3개, 새로 만듦) | `endAllPastEndDate`, `endAllOfPet`, `deleteAllOfPet` | `PrescriptionRepository`, `PrescriptionDoseTimeRepository`, `DoseRecordReader`, `DoseManager` |

- `PrescriptionManager`는 회원의 요청으로 처방 하나를 바꾼다. `PrescriptionCleaner`는 끝나는 날이 지났거나 반려동물이 떠난 처방을 이벤트와 스케줄로 정리(종료, 삭제)한다.
- `DoseDetailReader.findOn(pets, date, now)`: `doseReader.findScheduledOn` → 처방 조회 → `medicineReader.findPrescribed` → `doseRecordReader.findSummaries` → `DoseDetail`
- `DoseReader.findMarksIn(pets, month, now)`: 한 달의 복용 조회 → `doseRecordReader.findTypes` → `DailyDoseMark`
- `DoseManager.record(familyId, doseId, recorderId, newDoseRecord, now)`: `doseReader.findToChangeRecord` → `dose.record` → `doseRecordReader.findPrevious`로 중복 거절 → 저장 → 먹임이면 `DoseGiven` 발행 → `doseRecordReader.findSummary`
- `DoseManager.deleteAll(prescriptionIds, now)`: 처방들의 복용을 모두 삭제한다. `PrescriptionManager.delete`와 `PrescriptionCleaner.deleteAllOfPet`이 부른다.
- 알림의 `DoseGivenNotifier`, `DoseReminderNotifier`, `NudgeService`는 바뀌지 않는다.
- `MedicineReader`, `MedicineManager`, `PrescriptionReader`(7개)는 바뀌지 않는다.

### 서비스의 호출 순서
`DoseService`의 의존은 `FamilyValidator`, `PetReader`, `DoseReader`, `DoseDetailReader`, `DoseManager`다.

| 유스케이스 | 순서 |
|---|---|
| `findDoses` | `familyValidator.validateMember` → `petReader.findForRecords` → `doseDetailReader.findOn` |
| `findDoseMarks` | `familyValidator.validateMember` → `petReader.findForRecords` → `doseReader.findMarksIn` |
| `recordDose` | `familyValidator.validateMember` → `doseManager.record` |
| `cancelDoseRecord` | 바뀌지 않는다 |

`PrescriptionService`와 `MedicineService`는 바뀌지 않는다.

### DTO
DTO의 묶음은 바뀌지 않는다. 조회의 입력 DTO에 기본값을 채우는 메서드를 하나씩 더한다.

- `FindDose.dateOrToday(now)`: 날짜가 없으면 `now`의 날짜다.
- `FindDoseMark.monthOrThisMonth(now)`: 달이 없으면 `now`의 달이다.

### 트랜잭션
- `DoseService`는 트랜잭션을 열지 않는다. `DoseManager.record`가 연다. 복용의 잠금과 기록의 저장이 그 안에 있다.
- 구성원인지의 확인은 `cancelDoseRecord`처럼 트랜잭션 앞에서 한다.
- `DoseManager.deleteAll`과 `PrescriptionCleaner`의 메서드는 `@Transactional`을 선언한다.
