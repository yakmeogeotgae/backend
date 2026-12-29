# 운영 런북

운영 환경과 개발 서버를 다루는 순서다. 아래의 표에서 상황에 맞는 파일을 연다. 구성의 이유는 ADR-0028, ADR-0029, ADR-0030, ADR-0031, ADR-0032에, 환경 변수와 비밀 값 파일의 목록은 `deploy/.env.example`에 있다.

- 이 저장소는 공개다. 비밀 값과 맥미니의 이름, 주소, 계정 이름을 런북에 적지 않는다. `<…>`는 실행할 때 바꿔 적는다.
- "노트북에서"라고 적지 않은 명령은 맥미니에서 서버 전용 사용자의 로그인 셸(zsh)로 실행한다. SSH로 명령 하나만 실행하면 `docker`를 찾지 못한다.
- [alerts.md](runbook/alerts.md), [access-log.md](runbook/access-log.md), [dev-server.md](runbook/dev-server.md), [monitoring.md](runbook/monitoring.md)를 뺀 파일의 명령은 운영의 것이다.
- 맥미니의 기기 설정은 이 런북의 범위가 아니다.

## 상황마다 볼 파일
명령을 실행하기 전에 "셸을 열 때마다"와 "하면 안 되는 것"을 본다.

| 상황 | 파일 | 절 |
|---|---|---|
| 운영 장애 채널이나 개발 장애 채널에 알림이 왔다 | [alerts.md](runbook/alerts.md) | "알림마다 할 일" |
| 운영 장애 채널에 운영의 배포나 버전에 관한 알림이 왔다 | [prod-deploy.md](runbook/prod-deploy.md) | "알림을 받았을 때" |
| 운영 알림 채널에 알림이 왔다 | [prod-deploy.md](runbook/prod-deploy.md) | "알림을 받았을 때" |
| 배포·개발 채널에 알림이 왔다 | [dev-server.md](runbook/dev-server.md) | "알림을 받았을 때" |
| 비밀 값이 유출됐다 | [secrets.md](runbook/secrets.md) | "유출된 때" |
| 운영 DB의 데이터가 망가졌다 | [backup.md](runbook/backup.md) | "되살리기" |
| 운영 DB가 뜨지 않는다 | [backup.md](runbook/backup.md) | "DB가 뜨지 않을 때 되살리기" |
| 맥미니를 새로 마련했다 | [backup.md](runbook/backup.md) | "새 맥미니에서 되살리기" |
| 차단하면 안 되는 IP가 403을 받는다 | [block.md](runbook/block.md) | "풀기" |
| 공격하는 IP를 막는다 | [block.md](runbook/block.md) | "손으로 차단하기" |
| 서버의 오류나 요청을 찾는다 | [monitoring.md](runbook/monitoring.md) | "노트북에서 접속하기", "추적 id로 찾기" |
| 운영이나 개발 서버의 DB에서 누가 무엇을 봤는지 찾는다 | [access-log.md](runbook/access-log.md) | "기록 보기" |
| 모르는 IP나 프로그램이 접속했다 | [access-log.md](runbook/access-log.md) | "모르는 접속을 찾았을 때" |
| 알림이 안 왔다는 문의를 받았다 | [monitoring.md](runbook/monitoring.md) | "알림이 안 왔다는 문의를 받았을 때" |
| Grafana에 로그나 지표가 없다 | [monitoring.md](runbook/monitoring.md) | "로그가 들어오지 않을 때", "지표가 들어오지 않을 때" |
| 운영의 비밀 값을 바꾼다 | [secrets.md](runbook/secrets.md) | "DB 비밀번호 셋", "카카오와 Apple의 ID", "jwt_secret", "kakao_admin_key", "apple_private_key", "firebase_credentials", "tunnel_token" |
| 오래된 앱에 업데이트를 요구하거나 약관 변경을 알린다 | [secrets.md](runbook/secrets.md) | "앱 안내" |
| Grafana의 비밀번호나 수집기의 인증서를 바꾼다 | [monitoring.md](runbook/monitoring.md) | "비밀번호 바꾸기", "인증서 바꾸기" |
| 운영 장애 채널이나 개발 장애 채널의 웹훅 주소를 바꾼다 | [alerts.md](runbook/alerts.md) | "웹훅 주소 바꾸기" |
| 운영 알림 채널의 웹훅 주소를 바꾼다 | [prod-deploy.md](runbook/prod-deploy.md) | "웹훅 주소 바꾸기" |
| IP 차단의 API 키를 바꾼다 | [block.md](runbook/block.md) | "API 키 바꾸기" |
| 백업의 R2 키나 암호화 키를 바꾼다 | [backup.md](runbook/backup.md) | "R2 키 바꾸기", "암호화 키 바꾸기" |
| 개발 서버의 비밀 값을 바꾼다 | [dev-server.md](runbook/dev-server.md) | "비밀 값 바꾸기" |
| 개발 서버의 최소 버전이나 약관이 바뀌는 날을 바꾼다 | [dev-server.md](runbook/dev-server.md) | "앱 안내" |
| 운영에 새 버전을 내보낸다 | [prod-deploy.md](runbook/prod-deploy.md) | "내보내기" |
| 운영을 이전 버전으로 되돌리거나 손으로 배포한다 | [prod-deploy.md](runbook/prod-deploy.md) | "되돌리기", "손으로 배포하기" |
| 운영에 배포한 뒤 두 버전이 모두 뜨지 않는다 | [prod-deploy.md](runbook/prod-deploy.md) | "두 버전이 모두 뜨지 않을 때" |
| 개발 서버에 배포하거나 되돌린다 | [dev-server.md](runbook/dev-server.md) | "손으로 배포하기", "버전을 지정해 되돌리기" |
| 개발 서버의 DB를 비운다 | [dev-server.md](runbook/dev-server.md) | "DB 비우기" |
| 매달 1일의 정기 점검을 한다 | [checkup.md](runbook/checkup.md) | 처음부터 끝까지. 접속 기록은 [access-log.md](runbook/access-log.md)의 "매달 점검하기" |

저장소의 아래 파일은 배포가 맥미니에 반영하지 않는다. 바뀌면 손으로 한다.

| 바뀐 파일 | 파일 | 절 |
|---|---|---|
| `deploy/monitoring/`의 설정 | [monitoring.md](runbook/monitoring.md) | "설정을 바꿨을 때" |
| `deploy/monitoring/host-metrics.sh`, `yakmeogeotgae-metrics.plist` | [monitoring.md](runbook/monitoring.md) | "지표 스크립트 설치하기" |
| `deploy/deploy.sh` | [dev-server.md](runbook/dev-server.md), [prod-deploy.md](runbook/prod-deploy.md) | "자동 배포 켜기"의 4, "자동 배포 켜기"의 3. 개발 서버의 것을 먼저 하고, 운영의 것은 `main`에 병합한 뒤에 한다 |
| `deploy/dev/yakmeogeotgae-dev-deploy.plist` | [dev-server.md](runbook/dev-server.md) | "자동 배포 켜기"의 4와 6 |
| `deploy/yakmeogeotgae-deploy.plist` | [prod-deploy.md](runbook/prod-deploy.md) | "자동 배포 켜기"의 3과 4 |
| `deploy/access-log/` | [access-log.md](runbook/access-log.md) | "기록 켜기"의 1 |
| `deploy/block/` | [block.md](runbook/block.md) | "차단 켜기"의 7 |
| `deploy/backup/` | [backup.md](runbook/backup.md) | "백업 켜기"의 7 |

처음 한 번 하는 순서는 아래와 같다.

| 만들 것 | 파일 | 절 |
|---|---|---|
| 운영 환경 | [setup.md](runbook/setup.md) | 1부터 8까지 |
| 개발 서버 | [dev-server.md](runbook/dev-server.md) | "처음 구축", "자동 배포 켜기" |
| 운영의 자동 배포 | [prod-deploy.md](runbook/prod-deploy.md) | "자동 배포 켜기" |
| 운영자의 접속 기록 | [access-log.md](runbook/access-log.md) | "기록 켜기" |
| 로그와 지표의 수집기 | [monitoring.md](runbook/monitoring.md) | "처음 띄우기" |
| DB 백업 | [backup.md](runbook/backup.md) | "백업 켜기" |
| 장애 알림 | [alerts.md](runbook/alerts.md) | "알림 켜기" |
| IP 차단 | [block.md](runbook/block.md) | "차단 켜기" |

## 맥미니의 폴더
```
~/yakmeogeotgae/     700
├── repo/            이 저장소. 배포한 버전에 맞춰져 있다. Compose는 repo/deploy/compose.yaml과 repo/deploy/monitoring/compose.yaml을 읽는다
├── env              환경 변수 파일. 600
├── secrets/         비밀 값 파일 열넷. 다섯(grafana_admin_password, loki_tls_cert, loki_tls_key, discord_alert_webhook, discord_dev_alert_webhook)은 수집기의 것이고, discord_prod_deploy_webhook은 배포 스크립트의 것이다. 700, 파일은 600
├── block/           IP 차단의 API 키, Cloudflare의 ID, 예외 IP, 방금 알린 IP. 700, 파일은 600
├── backup/          DB 백업의 R2 키, Cloudflare의 ID, 공개 키. 700, 파일은 600
├── deploy/          자동 배포의 상태. 700
├── access-log/      맥미니의 SSH 접속 기록. SSH로 접속할 때마다 쓰고 Alloy가 읽는다. 700, 파일은 644
├── metrics/         컨테이너와 맥미니의 지표. yak-metrics가 1분마다 쓰고 Alloy가 읽는다. 700
└── dev/             개발 서버. 700
    ├── repo/        개발 서버의 체크아웃. Compose는 repo/deploy/dev/compose.yaml을 읽는다
    ├── env          환경 변수 파일. 600
    ├── secrets/     비밀 값 파일 여덟. 700, 파일은 600
    └── deploy/      자동 배포의 상태와 웹훅 주소. 웹훅은 IP 차단도 읽는다. 700
```

## 셸을 열 때마다
새 셸에서는 다시 정의한다. `yak`는 운영, `yakdev`는 개발 서버, `yakmon`은 수집기다. `umask 077`은 새 파일을 600으로 만든다.
```bash
umask 077
yak() { docker compose --env-file ~/yakmeogeotgae/env -f ~/yakmeogeotgae/repo/deploy/compose.yaml "$@"; }
yakdev() { docker compose --env-file ~/yakmeogeotgae/dev/env -f ~/yakmeogeotgae/dev/repo/deploy/dev/compose.yaml "$@"; }
yakmon() { docker compose --env-file ~/yakmeogeotgae/env -f ~/yakmeogeotgae/repo/deploy/monitoring/compose.yaml "$@"; }
```

## 하면 안 되는 것
맥미니에서는 다른 서비스의 컨테이너도 함께 돈다. 아래 명령은 운영 중인 맥미니에서 절대 실행하지 않는다.

| 명령 | 생기는 일 |
|---|---|
| `docker volume prune`, `docker system prune`, `docker container prune` | 멈춰 있는 컨테이너나 그때 쓰지 않는 볼륨이 지워진다. 다른 서비스의 것도 포함한다 |
| `docker compose down -v`, `yak down -v` | 이 서비스의 DB가 지워진다. 처음 구축하는 중이라 회원의 데이터가 없는 경우에는 [setup.md](runbook/setup.md)의 5대로 써도 된다 |
| `yakmon down -v` | 운영과 개발 서버의 보관한 로그와 지표가 모두 지워진다. 백업이 없어 되돌리지 못한다 |
| `docker stop $(docker ps -q)`처럼 모든 컨테이너를 고르는 명령 | 다른 서비스도 멈춘다 |

운영만 멈추는 명령은 `yak stop`이고, 다시 켜는 명령은 `yak up -d`다. 개발 서버의 명령은 [dev-server.md](runbook/dev-server.md)에 있다.
