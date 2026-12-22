# Plan: DB 백업과 복구 확인

- 상태: 승인
- spec: `docs/spec/244-db-backup.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 백업 스크립트 `deploy/backup/backup.sh` | AC-1, AC-2, AC-3, AC-4, AC-10 |
| 2 | launchd 설정 `deploy/backup/yakmeogeotgae-backup.plist` | AC-1 |
| 3 | 런북 `deploy/README.md`: 백업 | AC-7, AC-10, AC-11 |
| 4 | 런북 `deploy/README.md`: 복구. 노트북의 임시 DB에서 순서대로 해 본다 | AC-8, AC-9, AC-11 |
| 5 | 병합 전에 시험용 버킷으로 진짜 R2에 올리고, 지우기와 덮어쓰기를 시도하고, 받아서 되살린다 | AC-2, AC-5, AC-6, AC-8, AC-9 |
| 6 | 병합한 뒤 맥미니에 설치하고, 올라온 백업 하나를 노트북의 임시 DB에 되살린다 | AC-1, AC-2, AC-3, AC-4, AC-5, AC-6, AC-7, AC-8 |

## 구조
자바 코드와 Compose의 설정은 바꾸지 않는다. 설치와 실행은 IP 차단(`deploy/block/`)과 같은 방식을 쓴다.

### 도구
| 도구 | 쓰는 곳 | 설치 |
|---|---|---|
| `age` | 맥미니에서 암호화, 노트북에서 키 만들기와 풀기 | Homebrew |
| `curl` | R2에 올리기. S3의 서명은 `--aws-sigv4`로 한다 | macOS에 있음 |

### Cloudflare
| 항목 | 값 |
|---|---|
| 버킷 | `yakmeogeotgae-backup`. 위치는 Asia-Pacific, 공개 주소는 켜지 않는다 |
| Bucket lock rules | 버킷 전체, 7일 |
| Object Lifecycle Rules | 버킷 전체, 올린 지 30일 뒤 삭제 |
| API 키 | Account API token, `Object Read & Write`, 이 버킷 하나. 쓰기만 하는 권한은 R2에 없다 |

R2를 켜는 것은 담당자가 한다. 결제 수단을 요구하는 경우가 있다. 무료는 한 달에 10GB까지다.

### 맥미니의 파일
| 위치 | 내용 |
|---|---|
| `~/.local/bin/yak-backup` | 백업 스크립트의 복사본 |
| `~/yakmeogeotgae/backup/` (700) | `r2_key`(`<Access Key ID>:<Secret Access Key>` 한 줄, 600), `env`(계정 ID, 버킷 이름, 공개 키, 600) |
| `~/Library/LaunchAgents/yakmeogeotgae-backup.plist` | `StartCalendarInterval`의 `Minute`은 5 |
| `~/Library/Logs/yakmeogeotgae-backup.log` | 성공한 백업의 이름과 크기, 실패한 단계 |

### 스크립트의 순서
1. `docker exec yakmeogeotgae-db-1 pg_dump -U postgres -Fc yakmeogeotgae`의 출력을 파이프로 `age -r <공개 키>`에 넘겨, 암호화한 파일만 `~/yakmeogeotgae/backup/`의 임시 파일에 쓴다. 파이프의 어느 쪽이 실패해도 멈춘다(`pipefail`).
2. 임시 파일을 `<버킷>/<연-월-일>T<시분>.dump.age`로 올린다. 시각은 한국 시간이다. 파일의 SHA-256을 서명에 넣어, 도중에 깨진 파일은 R2가 거절한다. R2 키는 `curl -K -`로 넘긴다.
3. 이름과 크기를 기록한다. 실패하면 단계와 HTTP 상태를 기록하고 0이 아닌 값으로 끝낸다.
4. 끝날 때 임시 파일을 지운다. 전원이 끊겨 남은 임시 파일은 다음 실행이 지운다.

### 복구의 순서
새 맥미니에서는 "처음 구축"의 1부터 4까지 하고 DB만 띄운 뒤 2부터 한다.

1. 서버를 멈춘다. DB가 떠 있으면 지금 상태를 한 번 더 백업한다.
2. Cloudflare의 화면에서 백업을 노트북으로 받는다.
3. DB의 이름을 `yakmeogeotgae_old`로 바꾼다.
4. 노트북에서 `age -d`로 풀어 SSH로 맥미니의 `pg_restore --create --exit-on-error -d postgres`에 바로 넘긴다. DB와 테이블의 주인, 계정의 권한이 함께 돌아온다. 실패하면 만들다 만 DB를 지우고 이름을 되돌린다.
5. 회원 id의 시퀀스를 1,000 올린다.
6. 행의 수를 보고 서버를 켠다. 백업보다 새 마이그레이션은 서버가 켜지며 적용한다.
7. Grafana에서 백업의 시각 뒤에 있는 `[MemberService] 탈퇴` 로그로 되살아난 회원을 찾는다.
8. 이상이 없으면 `yakmeogeotgae_old`를 지운다. 백업 뒤에 탈퇴한 회원의 정보가 그 안에도 있다.

### 런북에서 바뀌는 것
- "백업과 복구" 절을 더한다.
- "맥미니의 폴더"에 `backup/`을, "유출된 때"의 표에 R2 키와 푸는 키를 더한다.

## 확인하는 방법
- 노트북: `HOME`을 임시 폴더로 바꾸고, `PATH`의 앞에 둔 가짜 `docker`와 `curl`로 단계마다 실패를 만든다. 실패마다 올리지 않는 것, 남은 파일, 기록, 종료 값을 본다. 스크립트에 시험용 설정을 넣지 않는다.
- 복구: 임시 PostgreSQL 컨테이너에 `deploy/db/accounts.sh`와 마이그레이션을 적용하고 가짜 데이터를 넣어 되살린다. 되살린 DB에 서버를 띄운다.
- 진짜 R2: 담당자가 시험용 버킷과 그 버킷만의 API 키를 만든다. 진짜 버킷에 시험 파일을 올리면 7일 동안 지우지 못한다. 확인한 뒤 시험용 버킷과 키를 지운다. 키는 대화에 붙이지 않는다.
- 30일 뒤의 삭제는 기다리지 않고 AC-7의 설정으로 본다.
- 결과는 명령과 출력으로 남겨 승인 ②에서 보인다. 병합한 뒤에 확인할 기준은 승인 ②에서 "병합 뒤 확인"으로 알린다.
