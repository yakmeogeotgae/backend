# Plan: 운영자의 접속 기록 1년 보관

- 상태: 승인
- spec: `docs/spec/325-operator-access-log.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | DB의 기록과 접속 규칙: `deploy/compose.yaml`, `deploy/db/pg_hba.conf`, `deploy/dev/db/pg_hba.conf`, `deploy/db/accounts.sh` | AC-2, AC-5, AC-7, AC-11 |
| 2 | SSH 기록 스크립트 `deploy/access-log/ssh-rc.sh` | AC-9 |
| 3 | 수집과 보관: `deploy/monitoring/config.alloy`, `deploy/monitoring/loki.yaml`, `deploy/monitoring/compose.yaml`, `deploy/.env.example` | AC-1, AC-3, AC-4, AC-8, AC-10, AC-12, AC-13, AC-14, AC-15 |
| 4 | 런북: `deploy/runbook/access-log.md` 더하기, `secrets.md`와 `dev-server.md`의 DB 비밀번호 바꾸기, `checkup.md`, `monitoring.md`, `deploy/README.md`, `docs/guide/documents.md`의 런북 목록 | AC-6, AC-16 |
| 5 | 병합한 뒤 맥미니에 적용하고 확인 | AC-1, AC-7, AC-8, AC-9 |

## 구조
자바 코드는 바꾸지 않는다.

### DB
개발 서버의 Compose는 운영의 `db`를 물려받아, 명령, 상태 확인, 이름표가 개발 서버에도 적용된다. 두 `pg_hba.conf`를 함께 고친다.

| 곳 | 값 |
|---|---|
| `command` | `log_connections=authorization`, `log_line_prefix='%m [%p] %q%u@%d %h %a '`를 더한다. 접속 기록은 계정마다 켜지 못해 모든 계정에 켜고, 수집할 때 고른다 |
| `accounts.sh` | 맨 끝에서 `ALTER ROLE postgres SET log_statement = 'all'`. 앞에 두면 계정을 만드는 비밀번호가 남는다 |
| `pg_hba.conf`의 `local` | `postgres`는 `trust`, `healthcheck`는 `scram-sha-256`. 나머지는 줄이 없어 거절된다 |
| 상태 확인 | `pg_isready`의 계정을 `healthcheck`로 바꾼다. 이 계정은 DB에 없다. `postgres`로 두면 5초마다 접속 기록이 남는다. 비밀번호를 묻는 데서 끝나면 DB가 답한 것으로 보고 로그가 남지 않는다 |
| `logging` | 터널과 나누고 이름표(`tag`)를 붙인다. 크기는 10MB 파일 3개 그대로다. 백업 한 번에 로그가 약 30KB 남는다 |

### SSH
- `~/.ssh/rc`로 설치한다. sshd가 접속마다 `sh`로 실행한다. `SSH_CONNECTION`의 첫 값(IP)과 시각을 `~/yakmeogeotgae/access-log/ssh.log`에 한 줄 적는다.
- 표준 출력에 아무것도 쓰지 않는다. 적지 못해도 접속은 된다.
- 폴더는 700, 파일은 644다. Alloy는 권한을 뺀 root라 600인 파일을 읽지 못한다.

### 수집
| 라벨 | 내용 |
|---|---|
| `{env="prod", service="db"}` | 운영 DB의 관리자 계정의 줄. 여러 줄을 한 건으로 묶은 뒤 `postgres@`가 아닌 것과 개발 서버의 것을 버린다 |
| `{service="ssh"}` | `ssh.log`의 줄. 시각은 줄에 적힌 것을 쓴다 |

- Alloy에 폴더를 읽기 전용으로 넘긴다. 폴더의 환경 변수는 `ACCESS_LOG_DIR`다.
- Loki: 두 라벨의 보관 기간을 400일로 두고 `deletion_mode: disabled`를 더한다. `max_query_length`를 401일로 늘려 한 번에 조회한다.

### 비밀번호 바꾸기
`psql`의 `\password`에 새 값을 표준 입력으로 두 번 넣는다. `psql`이 값을 해시로 바꿔 보내, 기록에는 해시만 남는다.

### 점검
`checkup.md`에 매달 볼 것으로 더한다.
- SSH 기록을 IP마다 세어, 모르는 IP가 없는지 본다.
- DB 접속을 프로그램마다 세어, `pg_dump`가 백업의 횟수와 맞고 모르는 프로그램이 없는지 본다.
- 기록을 끈 명령(`log_statement`)이 없는지 본다.

## 확인하는 방법
- 1부터 4까지는 노트북에서 가짜 비밀 값으로 운영, 개발 서버의 DB와 수집기를 띄워 확인한다. 앱 계정의 쿼리는 서버의 주소를 가진 임시 컨테이너로 보낸다.
- SSH 스크립트는 노트북에서 `SSH_CONNECTION`을 넣어 실행한다. sshd가 실제로 부르는 것(AC-1, AC-9)은 맥미니에서만 확인된다. 승인 ② 전에 담당자의 확인을 받고 맥미니에 스크립트만 설치해 본다.
- 5는 병합한 뒤에 한다. 운영의 DB를 다시 만드는 동안 요청이 실패한다. 결과는 승인 ②에서 "병합 뒤 확인"으로 알린다.
