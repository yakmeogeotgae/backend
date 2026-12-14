# Plan: 복용 자동 생성

- 상태: 승인
- spec: `docs/spec/161-dose-generation.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 먹이는 날의 판단 (`RepeatRule`, `Prescription`) | 도메인 테스트: AC-2~AC-11 |
| 2 | 마이그레이션, `Dose`의 속성과 만들기, 저장소 | 3의 테스트로 확인한다 |
| 3 | 오늘의 복용을 만드는 구현 계층 메서드와 0시에 부르는 스케줄러 | `DoseManagerTest`: AC-1, AC-12, AC-13, AC-14. 스케줄러는 테스트를 더하지 않는다(Spring의 기능) |
| 4 | 처방 삭제와 반려동물 삭제에서 복용 삭제 | `PrescriptionManagerTest`: AC-15 |
| 5 | 삭제한 가족의 처방 거르기 | `DoseManagerTest`: AC-16 |

## 구조
- `DoseScheduler`(`medication/presentation`): `scheduleToday()` → `doseManager.scheduleToday()`. 넘기기만 하는 흐름이라 서비스를 거치지 않는다
  - `@Scheduled(cron = "10 0 0 * * *")`: 0시 0분 10초. 작업이 0시보다 일찍 실행되면 전날을 오늘로 읽는다
- `DoseManager.scheduleToday()`(`medication/implement`): `@Transactional`
  1. 오늘을 한 번 읽는다
  2. `prescriptionReader.findDoseDay(today)`: 진행 중이고 삭제하지 않은 처방 가운데 `prescription.isDoseDay(today)`인 것. 반려동물의 가족이 삭제된 처방은 뺀다(`PrescriptionRepository`의 조회에서 `Pet`, `Family`를 조인)
  3. `prescriptionReader.findPrescriptionDoseTimes(prescriptionIds)`
  4. 오늘의 삭제하지 않은 복용을 `DoseRepository`에서 찾는다
  5. 없는 것만 `Dose.schedule(prescriptionId, today, doseTime)`으로 만들어 저장한다
- `Prescription.isDoseDay(date)`: 시작일과 끝나는 날 안이고 `repeatRule.includes(date)`
- `PrescriptionManager.delete()`, `deleteAllOfPet()`: 복용 시각과 함께 복용을 삭제한다. 지금의 트랜잭션을 쓴다
- 입력 DTO와 응답 DTO는 없다. 서비스는 없다
