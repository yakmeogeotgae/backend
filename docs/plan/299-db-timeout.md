# Plan: DB 대기 시간 상한과 메모리 부족 시 종료 설정

- 상태: 승인
- spec: `docs/spec/299-db-timeout.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `ErrorCode`에 새 코드, `GlobalExceptionHandler`에 DB를 기다리다 실패한 예외의 처리 | AC-2: `GlobalExceptionHandlerTest`에서 아래 "503으로 답하는 예외"마다 응답을 본다(매개변수화 테스트 하나). AC-3: `GlobalExceptionHandlerLogTest`에서 `ERROR` 로그를 본다 |
| 2 | `application.yml`의 연결 풀 설정 | AC-1: 통합 테스트 하나. 다른 트랜잭션이 잠근 행을 바꾸는 API를 부르고, 응답과 그 행이 그대로인 것을 본다. H2는 자기 기본값(약 2초)에, CI의 PostgreSQL은 이 설정(3초)에 걸린다 |
| 3 | `DoseScheduler`가 다시 실행하는 예외를 넓히기 | AC-4: `DoseSchedulerTest`의 다시 실행하는 테스트를 예외 셋의 매개변수화 테스트로 바꾼다 |
| 4 | 상한의 시간을 실행으로 확인 | AC-5, AC-6: 아래 "PostgreSQL로 확인하는 방법" |
| 5 | `Dockerfile`의 Java 옵션 | AC-7: 아래 "이미지로 확인하는 방법" |
| 6 | `deploy/runbook/alerts.md`의 "서버의 오류"에 DB를 기다리다 실패한 503도 든다고 적기 | AC-3의 로그가 이 알림의 조회에 걸리는 형식인지 읽는다 |

값은 설정이라 값을 확인하는 테스트는 쓰지 않는다(`.claude/rules/testing.md`의 "쓰지 않는 테스트").

## 구조
새 클래스는 없다. 새 이름은 `ErrorCode.DEFAULT_TEMPORARILY_UNAVAILABLE`과 `GlobalExceptionHandler.handleDatabaseUnavailable` 둘이다. 서비스와 구현 계층, 트랜잭션을 여는 곳은 바뀌지 않는다.

| 파일 | 바뀌는 것 |
|---|---|
| `src/main/resources/application.yml` | `spring.datasource.hikari`에 `maximum-pool-size: 10`, `connection-timeout: 3000`, `validation-timeout: 2000`, `data-source-properties.options: -c lock_timeout=3s -c statement_timeout=10s` |
| `ErrorCode` | `DEFAULT_TEMPORARILY_UNAVAILABLE`(503, `ERROR`) |
| `GlobalExceptionHandler` | 아래 표의 예외를 받는 처리기 하나 |
| `DoseScheduler` | 다시 실행하는 예외에 `QueryTimeoutException`과 `CannotCreateTransactionException`을 더한다 |
| `Dockerfile` | `-XX:+ExitOnOutOfMemoryError` |
| `.claude/rules/api-design.md` | "오류"의 표에 한 줄 (승인 ①에서 함께 받는다) |

- `connection-timeout`은 밀리초의 숫자로 적는다. `3s`로 적으면 앱이 시작하지 못한다(실행해서 확인).
- `validation-timeout`은 HikariCP의 문서에서 연결 대기 시간보다 짧아야 한다. 기본값이 5초라 함께 줄인다.
- 상한을 DB 계정(`ALTER ROLE`)이 아니라 연결의 설정에 둔다. `deploy/db/accounts.sh`는 빈 볼륨에서만 실행되어, 이미 있는 운영 DB에는 사람이 따로 적용해야 한다.
- H2는 `options`를 무시한다(실행해서 확인).

### 503으로 답하는 예외
PostgreSQL 18.7과 H2에서 상한에 걸리게 해서 난 예외다. 교착은 재현하지 않았고, Hibernate의 변환 코드에서 잠금 대기와 같은 예외로 바뀌는 것을 읽었다.

| 상황 | Spring의 예외 |
|---|---|
| 잠금 대기, 커밋할 때의 잠금 대기, 교착 | `PessimisticLockingFailureException` (`CannotAcquireLockException`의 부모) |
| 오래 걸리는 쿼리 | `QueryTimeoutException` |
| 트랜잭션을 시작할 때 연결을 얻지 못함 | `CannotCreateTransactionException` |
| 트랜잭션 없이 조회할 때 연결을 얻지 못함 | `DataAccessResourceFailureException` |

## PostgreSQL로 확인하는 방법
`TEST_DB_URL`로 임시 PostgreSQL 18.7 컨테이너를 쓰는 임시 테스트로 확인하고, 테스트는 커밋하지 않는다. 문서를 쓰며 쿼리의 상한만 5초로 바꾼 같은 설정으로 한 번 쟀고(잠금 3.03초, 쿼리 5.01초, 연결 3.01초, 마이그레이션 계정의 상한 0), 개발할 때 최종 값으로 다시 잰다.

1. 컨테이너에 마이그레이션 계정을 따로 만들고 `SPRING_FLYWAY_USER`, `SPRING_FLYWAY_PASSWORD`로 넘긴다.
2. 잠긴 행을 다른 스레드가 잠그게 하고, `pg_sleep(20)`을 실행하고, 연결 10개를 잡은 채 조회해서 걸린 시간을 잰다.
3. 임시 마이그레이션이 `current_setting('lock_timeout')`과 `current_setting('statement_timeout')`을 테이블의 주석에 적게 하고, 둘 다 0인지 본다. 테이블의 행에 적으면 테스트가 시작하며 지운다.

## 이미지로 확인하는 방법
1. 작업한 코드로 이미지를 만들고 `--restart unless-stopped`와 `JAVA_TOOL_OPTIONS=-Xmx40m`으로 띄운다. 서버가 시작하다가 힙이 모자란다.
2. 로그에 `Terminating due to java.lang.OutOfMemoryError`가 있고 `docker inspect`의 `RestartCount`가 느는지 본다.
3. 컨테이너와 이미지를 지운다.
