# Plan: 서버가 멈춘 날의 복용 생성

- 상태: 승인
- spec: `docs/spec/238-missed-dose-creation.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `DoseManager.scheduleToday()`가 오늘 0시 0분 10초 전에 생긴 복용 시각으로만 복용을 만든다 | `DoseManagerTest`: AC-4, AC-5(수정은 `PrescriptionManager.update()`로 한다). AC-2, AC-6은 테스트 하나로 확인한다. AC-3은 이미 있는 테스트로 확인한다 |
| 2 | `DoseScheduler.scheduleToday()`를 서버가 켜질 때도 실행한다 | AC-1은 코드의 위치로 확인한다(Spring의 기능) |

`scheduleToday()`를 부르는 기존 테스트 3개(`DoseManagerTest` 2개, `DoseSchedulerTest` 1개)는 복용 시각이 테스트를 실행한 때에 생겨 복용이 만들어지지 않는다. 복용 시각의 생성 시각을 어제로 바꾸는 준비를 더하고, 확인하는 값은 바꾸지 않는다.

`DoseReminderSchedulerTest`의 도우미 `cronOf`는 `@Scheduled`가 하나인 메서드만 찾는다. 둘 붙은 메서드에서도 cron이 있는 것을 찾게 고치고, 확인하는 값은 바꾸지 않는다.

## 구조
새 클래스와 DTO가 없다. 서비스는 없다. 새 공개 메서드는 `PrescriptionDoseTime.isCreatedBefore(dateTime)` 하나다.

- `DoseScheduler.scheduleToday()`(`medication/presentation`)
  - `@Scheduled(cron = "10 0 0 * * *")`: 그대로 둔다
  - `@Scheduled(initialDelay = 0)`를 더한다. 서버가 켜질 때 한 번 실행된다. 실패해도 서버는 켜지고 로그에 남는다. 스케줄 작업을 끈 테스트에서는 실행되지 않는다
- `DoseManager.scheduleToday()`(`medication/implement`): 트랜잭션은 지금과 같다
  1. 오늘 먹이는 날인 처방과 그 복용 시각을 읽는다
  2. 생성 시각(`createdAt`)이 오늘 0시 0분 10초보다 앞인 복용 시각만 남긴다(`isCreatedBefore`). 처방을 걸거나 수정하면 복용 시각의 행이 새로 생겨, 0시의 작업이 봤을 복용 시각만 남는다
  3. 오늘의 복용이 없는 시각만 만들어 저장한다
- `DoseManager.scheduleRestOfToday()`: 동작을 바꾸지 않는다. 방금 생긴 복용 시각으로 만들므로 2의 조건을 쓰지 않는다
