# Plan: 서버 이미지 구성

- 상태: 승인
- spec: `docs/spec/241-server-image.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `Dockerfile`과 `.dockerignore`를 쓴다 | AC-1, AC-3 |
| 2 | `deploy/compose.yaml`을 쓴다 | AC-1, AC-3, AC-4, AC-5, AC-6, AC-8, AC-9, AC-11, AC-12, AC-13 |
| 3 | `deploy/.env.example`을 쓴다 | AC-7 |
| 4 | `deploy/db/accounts.sh`를 쓴다 | AC-1, AC-2, AC-10 |
| 5 | `deploy/nginx/default.conf`를 쓴다 | AC-14, AC-15, AC-16, AC-17, AC-18, AC-19 |
| 6 | `deploy/db/pg_hba.conf`를 쓰고 Compose에서 DB와 서버의 주소를 정한다 | AC-8, AC-10, AC-20 |
| 7 | 임시 폴더에 만든 가짜 값으로 띄워 확인하고, 끝나면 컨테이너와 볼륨을 지운다 | AC-1, AC-2, AC-3, AC-5, AC-8, AC-9, AC-10, AC-11, AC-12, AC-14, AC-15, AC-16, AC-17, AC-18, AC-19, AC-20 |

테스트 코드는 쓰지 않는다. 실행해서 확인하고 명령과 출력을 근거로 남긴다.

## 구조
`src/`는 `application.yml`의 주석만 고친다. 운영의 비밀 값은 파일로 받아, "환경 변수로만 받는다"는 주석이 틀리다. CI의 JDK는 서버 이미지와 같은 Liberica를 쓴다(담당자 결정).

### `Dockerfile`
- `bellsoft/liberica-openjre-debian:25`(담당자 결정)에 `./gradlew bootJar`로 만든 jar를 넣는다. Dockerfile 안에서는 빌드하지 않는다(담당자 결정).
- root가 아닌 사용자로 실행한다.
- 종료 신호가 Java에 전달되는 exec 형식으로 실행하고 `-XX:MaxRAMPercentage=75`를 준다.
- `.dockerignore`는 jar만 빌드에 넘긴다. `.env`와 키가 이미지에 들어가지 않게 한다.

### `deploy/compose.yaml`
- 프로젝트 이름은 `yakmeogeotgae`다. 실행하는 폴더가 달라도 같은 볼륨을 쓴다.
- 실행: `docker compose --env-file <저장소 밖 파일> -f deploy/compose.yaml up -d`. 파일 맨 위에 주석으로 적는다.
- 비밀이 아닌 값은 서비스마다 필요한 것만 `environment`에 적어 넘긴다. 모두 `${이름:?}`로 적어 비면 실행을 거절한다.
- 비밀 값은 `secrets`로 서비스마다 필요한 파일만 넘긴다. 원본은 `${SECRETS_DIR}`의 값마다 한 파일이다.
- 모든 서비스에 `security_opt: no-new-privileges:true`와 `restart: unless-stopped`를 둔다.

| 서비스 | 네트워크 | 내용 |
|---|---|---|
| `server` | `app`, `db` | 이미지 `${SERVER_IMAGE}`, 연결 풀은 앱 계정, Flyway는 마이그레이션 계정, `mem_limit: 2g`, `stop_grace_period: 60s`, `cap_drop: [ALL]`, 포트를 열지 않음, `db`가 연결을 받은 뒤 시작 |
| `nginx` | `edge`, `app` | 버전을 고정한 `nginxinc/nginx-unprivileged`, `cap_drop: [ALL]`, 포트 `127.0.0.1:8080:8080`, `deploy/nginx/`를 읽기 전용으로 붙임, 로그 파일 10MB 3개까지 |
| `db` | `db` | `postgres:18.7`, DB 이름은 `yakmeogeotgae`, 관리자 계정은 `postgres`, 이름 있는 볼륨을 `/var/lib/postgresql`에 붙임, `deploy/db/accounts.sh`를 `/docker-entrypoint-initdb.d`에, `deploy/db/pg_hba.conf`를 `hba_file`로 읽기 전용으로 붙임, 포트를 열지 않음, 상태 확인 |
| `tunnel` | `edge` | 버전을 고정한 `cloudflare/cloudflared`, `--token-file`로 토큰을 읽음, `cap_drop: [ALL]`. 목적지는 `http://nginx:8080`이다 |

`db` 네트워크는 `internal: true`다. `edge`는 서브넷을 고정해, nginx가 그 서브넷에서 온 `CF-Connecting-IP`만 요청한 쪽의 IP로 믿는다. `db`도 서브넷을 고정해 `server`의 주소를 `172.31.242.10`으로 정한다.

### DB 계정 (`deploy/db/accounts.sh`)
DB를 처음 만들 때 한 번 실행된다. 비밀번호는 `/run/secrets`의 파일에서 읽는다.

| 계정 | 쓰는 곳 | 권한 |
|---|---|---|
| `postgres` | 사람 | 관리자 |
| `yakmeogeotgae_migrator` | `server`의 Flyway | DB와 테이블의 주인 |
| `yakmeogeotgae_app` | `server`의 연결 풀 | 접속, 테이블의 데이터 읽기·넣기·고치기·지우기 |

### DB의 접속 규칙 (`deploy/db/pg_hba.conf`)
| 접속 | 받는 것 |
|---|---|
| DB 컨테이너 안 (`docker exec`) | 모든 계정. 관리와 백업에 쓴다 |
| `172.31.242.10` (`server`) | `yakmeogeotgae_app`, `yakmeogeotgae_migrator`. 비밀번호 확인 |
| 그 밖 | 거절 |

### `deploy/nginx/default.conf`
- `/api/`와 `/actuator/health`만 `server:8080`에 전달하고 나머지는 404다.
- 요청할 때 Docker DNS로 서버의 주소를 찾는다.
- 요청 횟수는 IP마다 센다. `/api/v1/auth/login`은 `rate=5r/m burst=4`, 그 밖은 `rate=10r/s burst=20`이다. `/actuator/health`는 세지 않는다.
- 접속 로그는 JSON 한 줄이고 표준 출력에 쓴다.

### 환경 변수 (`deploy/.env.example`)
`SERVER_IMAGE`, `SECRETS_DIR`, `KAKAO_APP_ID`, `APPLE_CLIENT_IDS`, `APPLE_TEAM_ID`, `APPLE_KEY_ID`

- `API_DOCS_ENABLED`는 넘기지 않는다. 운영에서는 API 문서가 닫혀 있다.
- 비밀 값 파일의 이름과 만드는 법, 폴더 700과 파일 600을 주석으로 적는다.

### 비밀 값 (`${SECRETS_DIR}`의 파일)
| 파일 | 받는 서비스 | 읽는 방법 |
|---|---|---|
| `postgres_password` | `db` | `POSTGRES_PASSWORD_FILE` |
| `db_app_password` | `db`, `server` | 계정 스크립트, `spring.datasource.password` |
| `db_migration_password` | `db`, `server` | 계정 스크립트, `spring.flyway.password` |
| `jwt_secret` | `server` | `JWT_SECRET` |
| `apple_private_key` | `server` | `APPLE_PRIVATE_KEY` |
| `firebase_credentials` | `server` | `FIREBASE_CREDENTIALS` |
| `tunnel_token` | `tunnel` | `--token-file` |

`server`는 `SPRING_CONFIG_IMPORT=configtree:/run/secrets/`로 파일을 설정 값으로 읽는다. 파일을 붙이는 이름(`target`)은 위 표의 읽는 이름이다.
