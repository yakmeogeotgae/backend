# Plan: 비동기 실행기와 예외 처리, MDC 설정

- 상태: 승인
- spec: `docs/spec/202-async-executor.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 요청마다 `traceId`를 MDC에 넣고 로그의 형식에 보이기 (`MdcFilter`) | AC-7, AC-8 |
| 2 | 비동기 작업으로 MDC를 넘기기 (`MdcTaskDecorator`) | AC-10 |
| 3 | 비동기 작업의 예외를 로그로 남기기 (`AsyncExceptionHandler`) | AC-4, AC-5 |
| 4 | 알림 실행기와 공용 실행기 만들기 (`AsyncConfig`) | AC-1, AC-3, AC-11, AC-12 |
| 5 | `DoseGivenNotifier`의 `try-catch`를 지우고 새 설정으로 동작하는지 확인 | AC-2, AC-6, AC-9 |

## 구조
| 패키지 | 클래스 | 하는 일 |
|---|---|---|
| `shared/logging` | `MdcFilter` | 가장 먼저 실행하는 필터. 요청마다 `traceId`를 만들어 MDC에 넣고, 끝나면 MDC를 모두 비운다 |
| `shared/logging` | `MdcTaskDecorator` | 맡긴 스레드의 MDC를 작업을 실행하는 스레드에 넣고, 끝나면 앞의 것으로 되돌린다 |
| `shared/error` | `AsyncExceptionHandler` | `AsyncUncaughtExceptionHandler`. `CustomException`은 `ErrorCode`의 로그 수준, 그 밖은 `ERROR`다 |
| `shared/config` | `AsyncConfig` | `AsyncConfigurer`. 실행기와 예외 핸들러를 등록한다 |

- 실행기는 둘이다. `AsyncConfig`에서 `new ThreadPoolTaskExecutor()`로 만들고 값을 바로 적는다. 둘 다 `MdcTaskDecorator`를 쓴다.
  - `notificationExecutor`: `@Async("notificationExecutor")`로 고른다. 스레드 이름은 `notification-`으로 시작한다.
  - `applicationTaskExecutor`: 이름 없는 `@Async`가 쓴다. Spring Boot의 기본 실행기와 같은 이름이다. 스레드 이름은 `async-`로 시작한다. 가득 차면 `CallerRunsPolicy`를 쓴다.
- 알림 실행기의 대기열이 가득 차면 거절 처리기가 `WARN` 로그만 남기고 작업을 버린다. 예외를 던지지 않는다. 거절은 요청의 스레드에서 일어나 로그에 그 요청의 `traceId`가 있다.
- 로그의 형식은 `application.yml`의 `logging.pattern.correlation` 한 줄이다. `traceId`가 없으면 `SYSTEM`을 보인다.
- `DoseGivenNotifier`는 `@Async("notificationExecutor")`와 `@TransactionalEventListener`를 그대로 쓰고 예외를 잡지 않는다.
- DTO, 서비스, 트랜잭션의 변경이 없다.
- AC-3은 앱 전체를 띄워 확인한다. 알림을 보내는 작업이 DB를 읽으므로, 작업이 끝난 뒤에 DB의 연결이 닫혀야 한다.
