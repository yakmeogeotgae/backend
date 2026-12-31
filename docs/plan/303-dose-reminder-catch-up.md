# Plan: 복용 알림의 밀림과 건너뛴 분 따라잡기

- 상태: 승인
- spec: `docs/spec/303-dose-reminder-catch-up.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 확인하지 않은 분을 기억하고 따라잡기 (`DoseReminderTracker`) | AC-1, AC-2, AC-3, AC-4, AC-5. `DoseReminderTrackerTest` |
| 2 | `DoseReminderScheduler`가 `DoseReminderTracker`를 부르게 하기 | `DoseReminderSchedulerTest`의 기존 두 테스트 |
| 3 | 미복용 알림의 실행기 (`AsyncConfig.doseReminderExecutor`, `DoseReminderSender.send`의 `@Async`) | AC-7. `DoseReminderNotifierTest`에 더한다 |
| 4 | `deploy/compose.yaml`의 `stop_grace_period`를 70s로 늘리고 주석을 "실행기 셋"으로 고치기 | AC-8 |
| 5 | `deploy/monitoring/grafana/dashboards/server.json`의 "푸시 실행기" 패널에 `doseReminderExecutor`의 대기와 보내는 중을 더하기 | JSON을 읽을 수 있는지 `jq`로 본다 |
| 6 | `deploy/runbook/alerts.md`의 "복용 알림의 확인이 멈춤" 줄에 적기: 다시 돌면 5분 전 것까지 가고, 서버를 다시 만들면 그것도 가지 않는다 | 문서 |

AC-1의 제목, 본문, 데이터와 AC-6은 이미 있는 테스트가 확인한다. `DoseReminderNotifierTest`와 `DoseReaderTest`의 `findToRemind` 테스트는 지난 시각을 넘겨 부르고, 기록이 있는 복용을 함께 넣는다.

## 구조
서비스는 없다. 스케줄 작업이 구현 계층을 부른다.

| 계층 | 더하거나 바꾸는 것 |
|---|---|
| 표현 | `DoseReminderScheduler`: `DoseReminderNotifier` 대신 `DoseReminderTracker`를 부른다. 클래스와 메서드의 이름은 바꾸지 않는다. Grafana의 알림 규칙이 메서드 이름 `notifyReminders`로 지표를 찾는다 |
| 구현 | 새 클래스 `DoseReminderTracker`, 새 공개 메서드 `notifyUnchecked(now)` |
| 구현 | `DoseReminderSender.send`: `@Async("doseReminderExecutor")` |
| `shared` | `AsyncConfig`에 빈 `doseReminderExecutor`. 스레드 이름은 `dose-reminder-`로 시작한다. 가득 차면 `notificationExecutor`와 같은 `discard`로 버린다 |

보내는 순서:
1. `DoseReminderScheduler`가 매분 20초에 지금 시각을 읽어 `DoseReminderTracker.notifyUnchecked(now)`를 부른다
2. `DoseReminderTracker`는 다음에 확인할 분을 필드에 기억한다. 처음 부르면 지금 분이다. 지금보다 5분 넘게 앞이면 5분 전으로 당긴다
3. 다음에 확인할 분부터 지금 분까지 1분씩 `DoseReminderNotifier.notifyReminders(분)`을 부르고, 성공할 때마다 다음 분으로 넘긴다. 예외는 잡지 않는다. 실패한 분에서 멈추고 다음 실행이 그 분부터 다시 한다. 스케줄 작업의 실패가 지표와 `ERROR` 로그에 지금처럼 남는다
4. 보내기로 한 알림의 수를 더해 돌려준다. `DoseReminderNotifier`와 그 아래는 바꾸지 않는다

- 의존: `DoseReminderTracker`는 `DoseReminderNotifier`다.
- 상태를 `DoseReminderNotifier`에 두지 않는 이유: 테스트가 한 빈을 함께 쓰며 시각을 앞뒤로 바꿔 부른다. 기억한 분이 다음 테스트에 남는다.
- 입력 DTO와 응답 DTO: 없다.
- 트랜잭션: 새로 선언하지 않는다.

## 테스트에서 주의할 것
- `DoseReminderTrackerTest`는 Spring 없이 `new DoseReminderTracker(목)`으로 쓴다. 어느 분으로 부르는지가 요구라 `DoseReminderNotifier`를 목으로 둔다.
- `DoseReminderSchedulerTest`의 건수 테스트는 같은 분에 스케줄러를 두 번 부른다. 이제 확인한 분은 다시 확인하지 않아 두 번째가 0건이 된다. 부를 때마다 새 `DoseReminderScheduler`와 `DoseReminderTracker`를 만들어 부른다. 확인하는 내용은 바꾸지 않는다.
- AC-7은 `DoseGivenNotifierTest`의 대기열 테스트와 같은 모양이다. 버린 작업은 `AsyncTasks.forgetDiscarded()`로 뺀다.

## 다른 티켓과 맞출 것
- #315(#301)가 먼저 병합되면 `deploy/runbook/monitoring.md`의 "알림이 안 왔다는 문의를 받았을 때"가 생긴다. rebase한 뒤 그 표에 미복용 알림은 5분까지 늦게 갈 수 있다고 적는다.
