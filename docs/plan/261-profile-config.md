# Plan: 로컬, 개발 서버, 운영의 설정 분리

- 상태: 승인
- spec: `docs/spec/261-profile-config.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 로컬 DB의 Compose 파일, `application-local.yml`의 DB 접속 정보와 API 문서 | AC-1, AC-2: 빈 볼륨으로 DB를 띄우고 `.github/scripts/ci-fake-env.sh`의 가짜 값으로 `bootRun`을 실행한다. 상태 확인과 문서의 두 경로를 부른다 |
| 2 | `application-prod.yml`의 DB 접속 정보, `deploy/compose.yaml`에서 옮긴 환경 변수 지우기, CI의 마이그레이션 확인 | AC-5: 아래 "Compose로 확인하는 방법". AC-7: CI와 같은 환경 변수로 로컬의 빈 PostgreSQL에서 먼저 실행하고, PR의 CI에서 확인한다 |
| 3 | `application-dev.yml`, `deploy/dev/compose.yaml`의 프로필 | AC-3, AC-4: 아래 "Compose로 확인하는 방법" |
| 4 | `API_DOCS_ENABLED` 없애기, 설정 파일의 주석 맞추기 | 저장소의 병합한 spec, plan, 일지 밖에 `API_DOCS_ENABLED`가 없다. `ApiDocsTest`가 그대로 통과한다 |
| 5 | 비밀 값 확인 | AC-6: 바뀐 파일을 읽고, PR의 CI에서 비밀 값 검사가 통과한다 |

설정 값이라 테스트를 새로 쓰지 않는다(`.claude/rules/testing.md`의 "쓰지 않는 테스트").

## 구조
새 클래스와 공개 메서드는 없다.

| 파일 | 바뀌는 것 |
|---|---|
| `compose.yaml` (새 파일) | 로컬 DB. 프로젝트 이름은 `yakmeogeotgae-local`, 이미지는 운영과 같은 `postgres:18.7`, 포트는 `127.0.0.1:5433`, 볼륨 하나. `docker compose up -d`로 띄운다. `deploy/`에 두면 로컬 DB만 고쳐도 개발 서버에 배포되어 최상위에 둔다 |
| `src/main/resources/application.yml` | API 문서는 닫음(`false`)으로 고정한다. DB 접속 정보의 주석을 고친다 |
| `src/main/resources/application-local.yml` | `spring.datasource`의 주소, 계정, 비밀번호. springdoc의 두 설정을 켠다. 로컬 DB를 띄우는 명령을 주석에 적는다 |
| `src/main/resources/application-dev.yml` (새 파일) | `spring.datasource`의 주소와 계정, `spring.flyway.user`, springdoc의 두 설정, `server.forward-headers-strategy: framework`, `logging.config: classpath:logback-prod.xml` |
| `src/main/resources/application-prod.yml` | `spring.datasource`의 주소와 계정, `spring.flyway.user` |
| `src/main/resources/logback-prod.xml` | 주석에 `dev`도 쓴다고 적는다 |
| `deploy/compose.yaml` | `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_FLYWAY_USER`를 지운다. `SPRING_PROFILES_ACTIVE: prod`와 `SPRING_CONFIG_IMPORT`는 남긴다 |
| `deploy/dev/compose.yaml` | `SPRING_PROFILES_ACTIVE: dev`를 적고 `API_DOCS_ENABLED`, `SERVER_FORWARD_HEADERS_STRATEGY`를 지운다 |
| `.github/workflows/ci.yml` | 마이그레이션 확인에 `SPRING_FLYWAY_USER`와 `SPRING_FLYWAY_PASSWORD`를 더한다. 없으면 `application-prod.yml`의 마이그레이션 계정으로 접속해 실패한다 |

- `dev`와 `prod`의 DB 주소에는 `logServerErrorDetail=false`를 남긴다. Flyway의 연결은 `application.yml`의 연결 풀 설정을 받지 않는다.
- 환경 변수와 `/run/secrets`의 값은 jar 안의 프로필 파일보다 먼저 쓰인다. CI는 이것으로 DB 주소와 계정을 바꾼다.

## Compose로 확인하는 방법
맥미니의 운영과 개발 서버는 건드리지 않고 개발하는 컴퓨터에서 확인한다.

1. 작업한 코드로 서버 이미지를 만들고, 스크래치 폴더에 가짜 비밀 값 파일과 환경 변수 파일을 둔다.
2. `deploy/dev/compose.yaml`로 `db`, `server`, `nginx`만 띄운다. 터널은 띄우지 않는다.
3. 서버의 로그에서 프로필과 형식을, `pg_stat_activity`에서 앱의 계정을, 테이블의 주인에서 마이그레이션 계정을 확인한다.
4. `127.0.0.1:8081`로 상태 확인과 API 문서를 부른다. 문서는 `Host: api-dev.example.com`을 넘겨 부르고, 문서에 적힌 서버 주소가 `https://api-dev.example.com`인지 본다. `https`는 nginx가 넘긴다.
5. 만든 컨테이너와 볼륨을 지우고, `deploy/compose.yaml`로 2번부터 다시 한다. API 문서의 404는 서버 컨테이너에 직접 물어 확인한다. nginx는 문서의 경로를 서버로 보내지 않는다.
