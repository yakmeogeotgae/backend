# Plan: 운영 로그 설정

- 상태: 승인
- spec: `docs/spec/240-operational-logging.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 스케줄 작업에 실행마다 추적 id를 붙인다. `application.yml`의 "스케줄 작업에는 SYSTEM" 주석을 고친다 | AC-1, AC-2 |
| 2 | `deploy/compose.yaml`의 nginx에만 있는 Docker 로그 크기 제한을 네 서비스가 같이 쓰게 한다 | AC-3 |
| 3 | `logback-local.xml`, `logback-prod.xml`과 그것을 고르는 `application-local.yml`, `application-prod.yml`을 만든다. Compose의 서버를 `prod`로 실행한다 | AC-4, AC-5, AC-6 |
| 4 | 스케줄 작업이 성공하면 건수를 로그로 남긴다 | AC-7, AC-8 |

테스트

| 테스트 | 위치 | 수용 기준 |
|---|---|---|
| 스케줄 작업은 실행마다 다른 추적 id를 가지고, 끝나면 남지 않는다 | `SchedulingConfigTest` | AC-1 |
| 스프링이 만든 스케줄러의 작업에 추적 id가 보인다 | `SchedulingConfigTest` | AC-1 |
| 스케줄 작업이 실패하면 실패를 처리하는 곳에서 그 실행의 추적 id가 보인다 | `SchedulingConfigTest` | AC-2 |
| 오늘의 복용을 만들면 만든 건수를, 만들 것이 없으면 0건을 로그에 남긴다 | `DoseSchedulerTest` (새로) | AC-7 |
| 기간이 지난 처방을 종료하면 종료한 건수를 로그에 남긴다 | `PrescriptionSchedulerTest` (새로) | AC-7 |
| 보낼 알림이 있으면 건수를 로그에 남기고, 없으면 남기지 않는다 | `DoseReminderSchedulerTest` | AC-8 |

- 비동기 작업에 추적 id를 넘기는 것은 `MdcTaskDecoratorTest`가 이미 확인한다(AC-2).
- 작업 2는 `docker compose config`의 출력으로 확인한다.
- 작업 3은 서버를 `local`과 `prod`로 한 번씩 실행해 로그의 모양과 수준을 확인한다.
- CI의 "Migration check"가 `prod` 프로필로 서버를 시작하게 해, 운영의 로그 설정을 읽지 못하면 CI가 실패하게 한다.

## 구조
DTO와 트랜잭션은 바뀌지 않는다.

| 클래스, 파일 | 내용 |
|---|---|
| `shared/logging/TraceId` (새로, package-private) | `generate()`. `MdcFilter`의 추적 id 만드는 코드를 옮겨 둘이 같이 쓴다 |
| `shared/logging/ScheduledTraceDecorator` (새로, `TaskDecorator`) | 실행마다 추적 id를 넣고, 끝나면 MDC를 비운다. 빈으로 등록하지 않는다 |
| `shared/config/SchedulingConfig` | `ThreadPoolTaskSchedulerCustomizer scheduledTraceCustomizer()` 빈이 스케줄러의 `TaskDecorator`를 위의 것으로 정한다 |
| `logback-local.xml`, `logback-prod.xml` (새로) | 콘솔에만 쓴다. 항목은 시각, 수준, 추적 id, 스레드, 로거, 내용의 순서다 |
| `application-local.yml`, `application-prod.yml` (새로) | `logging.config`만 적는다 |
| `DoseManager.scheduleToday()`, `PrescriptionCleaner.endAllPastEndDate()`, `DoseReminderNotifier.notifyReminders(now)` | `void` 대신 만들거나, 종료하거나, 보내기로 한 건수(`int`)를 돌려준다 |
| `DoseScheduler`, `PrescriptionScheduler`, `DoseReminderScheduler` | 돌려받은 건수를 로그로 남긴다. 트랜잭션이 커밋된 뒤라, 저장에 실패하면 성공 로그가 남지 않는다 |

- `TaskDecorator` 빈이 하나 더 생기면 Spring Boot와 `AsyncConfig`가 고를 것이 둘이 되어, 빈으로 등록하지 않는다.
- 프로필 없이 실행하면(테스트 포함) 지금처럼 `application.yml`의 로그 형식을 쓴다.
