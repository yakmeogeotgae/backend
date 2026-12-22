# 운영 런북

운영 환경과 개발 서버를 처음 만들고, 비밀 값을 바꾸고, 개발 서버에 배포하고 되돌리고, 로그와 지표를 보고, 장애 알림을 켜고 받은 알림을 처리하고, 공격하는 IP를 차단하고, 운영 DB를 백업하고 되살리는 순서다. "개발 서버"와 "로그와 지표 보기" 절을 뺀 명령은 운영의 것이다. 구성의 이유는 ADR-0028, ADR-0029, ADR-0030, ADR-0031, ADR-0032에, 환경 변수와 비밀 값 파일의 목록은 `deploy/.env.example`에 있다.

- 이 저장소는 공개다. 비밀 값과 맥미니의 이름, 주소, 계정 이름을 이 파일에 적지 않는다. `<…>`는 실행할 때 바꿔 적는다.
- "노트북에서"라고 적지 않은 명령은 맥미니에서 서버 전용 사용자의 로그인 셸(zsh)로 실행한다. SSH로 명령 하나만 실행하면 `docker`를 찾지 못한다.
- 맥미니의 기기 설정은 이 런북의 범위가 아니다.

## 맥미니의 폴더
```
~/yakmeogeotgae/     700
├── repo/            이 저장소. Compose는 repo/deploy/compose.yaml과 repo/deploy/monitoring/compose.yaml을 읽는다
├── env              환경 변수 파일. 600
├── secrets/         비밀 값 파일 열하나. 넷(grafana_admin_password, loki_tls_cert, loki_tls_key, discord_alert_webhook)은 수집기의 것이다. 700, 파일은 600
├── block/           IP 차단의 API 키, Cloudflare의 ID, 예외 IP. 700, 파일은 600
├── backup/          DB 백업의 R2 키, Cloudflare의 ID, 공개 키. 700, 파일은 600
├── metrics/         컨테이너와 맥미니의 지표. yak-metrics가 1분마다 쓰고 Alloy가 읽는다. 700
└── dev/             개발 서버. 700
    ├── repo/        개발 서버의 체크아웃. Compose는 repo/deploy/dev/compose.yaml을 읽는다
    ├── env          환경 변수 파일. 600
    ├── secrets/     비밀 값 파일 일곱. 700, 파일은 600
    └── deploy/      자동 배포의 웹훅 주소와 상태. 700
```

## 셸을 열 때마다
아래의 `yak`는 이 함수다. 새 셸에서는 다시 정의한다. `umask 077`은 새 파일을 600으로 만든다.
```bash
umask 077
yak() { docker compose --env-file ~/yakmeogeotgae/env -f ~/yakmeogeotgae/repo/deploy/compose.yaml "$@"; }
```

## 하면 안 되는 것
맥미니에서는 다른 서비스의 컨테이너도 함께 돈다. 아래 명령은 운영 중인 맥미니에서 절대 실행하지 않는다.

| 명령 | 생기는 일 |
|---|---|
| `docker volume prune`, `docker system prune`, `docker container prune` | 멈춰 있는 컨테이너나 그때 쓰지 않는 볼륨이 지워진다. 다른 서비스의 것도 포함한다 |
| `docker compose down -v`, `yak down -v` | 이 서비스의 DB가 지워진다. 처음 구축하는 중이라 회원의 데이터가 없는 경우에는 5단계대로 써도 된다 |
| `yakmon down -v` | 운영과 개발 서버의 보관한 로그와 지표가 모두 지워진다. 백업이 없어 되돌리지 못한다 |
| `docker stop $(docker ps -q)`처럼 모든 컨테이너를 고르는 명령 | 다른 서비스도 멈춘다 |

운영만 멈추는 명령은 `yak stop`이고, 다시 켜는 명령은 `yak up -d`다. 개발 서버의 명령은 "개발 서버"에 있다.

## 처음 구축
### 1. 폴더와 저장소
```bash
mkdir -m 700 ~/yakmeogeotgae ~/yakmeogeotgae/secrets
git clone https://github.com/yakmeogeotgae/backend.git ~/yakmeogeotgae/repo
```
확인:
```bash
git -C ~/yakmeogeotgae/repo status -sb
```
기대 결과: `## develop...origin/develop` 한 줄이 나온다.

### 2. 비밀 값 파일
"셸을 열 때마다"를 먼저 실행한다. DB 비밀번호 셋과 `jwt_secret`은 새로 만든다.
```bash
cd ~/yakmeogeotgae/secrets
for name in postgres_password db_app_password db_migration_password; do openssl rand -hex 32 > $name; done
openssl rand -base64 48 > jwt_secret
```

`apple_private_key`는 아래 명령을 실행하고, 내용을 붙여 넣은 뒤 Enter와 Ctrl-D를 누른다. 값이 셸의 기록에 남지 않는다.
```bash
cat > apple_private_key
```

`firebase_credentials`는 "비밀 값 바꾸기"의 "firebase_credentials" 1부터 3까지로 넣는다.

준비되지 않은 키는 서버가 뜨는 가짜 값을 넣는다. 가짜 값으로는 Apple 토큰 해지와 푸시가 되지 않는다. 키가 준비되면 "비밀 값 바꾸기"로 넣는다.
```bash
openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -pkeyopt ec_param_enc:named_curve -out apple_private_key
```
```bash
key=$(openssl genrsa 2048 2>/dev/null | openssl pkcs8 -topk8 -nocrypt | awk '{printf "%s\\n",$0}')
print -r -- "{\"type\":\"service_account\",\"project_id\":\"placeholder\",\"private_key_id\":\"placeholder\",\"private_key\":\"$key\",\"client_email\":\"placeholder@placeholder.iam.gserviceaccount.com\",\"client_id\":\"0\",\"token_uri\":\"https://oauth2.googleapis.com/token\"}" > firebase_credentials
unset key
```

`tunnel_token`은 6단계에서 받는다. 그때까지 가짜 값을 둔다.
```bash
echo placeholder > tunnel_token
```

가짜 값을 뺀 파일의 내용을 비밀번호 관리자에 넣는다. 원본은 비밀번호 관리자의 것이다.

확인:
```bash
stat -f '%Lp %Su %z %N' ~/yakmeogeotgae/secrets ~/yakmeogeotgae/secrets/*
```
기대 결과: 폴더는 700, 파일 일곱은 600이고 주인은 서버 전용 사용자다. 크기(세 번째 값)가 0인 파일이 없다.

### 3. 환경 변수 파일
`<커밋 SHA>`는 4단계에서 만드는 이미지의 태그다. 준비되지 않은 ID는 `KAKAO_APP_ID`에 `1`, `APPLE_*`에 `placeholder`를 적는다. 가짜 ID로는 그 로그인이 되지 않는다.
```bash
cat > ~/yakmeogeotgae/env <<END
SERVER_IMAGE=yakmeogeotgae-server:<커밋 SHA>
SECRETS_DIR=$HOME/yakmeogeotgae/secrets
KAKAO_APP_ID=<카카오 앱 ID>
APPLE_CLIENT_IDS=<앱 ID>
APPLE_TEAM_ID=<Team ID>
APPLE_KEY_ID=<Key ID>
END
```
확인:
```bash
stat -f '%Lp %Su %N' ~/yakmeogeotgae/env
yak config --quiet && echo ok
```
기대 결과: 600이고 주인은 서버 전용 사용자다. `ok`가 나온다. 빠진 환경 변수가 있으면 그 이름이 나온다.

### 4. 서버 이미지
노트북에서 최신 `develop`을 체크아웃한 저장소의 맨 위 폴더에서 실행한다. `--no-cache`가 없으면 Debian의 패키지를, `--pull`이 없으면 베이스 이미지를 다시 받지 않는다.
```bash
image=yakmeogeotgae-server:$(git rev-parse HEAD)
./gradlew bootJar
docker build --no-cache --pull -t $image .
docker save $image | gzip | ssh <맥미니> 'zsh -lc "docker load"'
echo $image
```
확인 (맥미니에서):
```bash
docker image ls yakmeogeotgae-server
```
기대 결과: 노트북에서 나온 태그가 있고, `~/yakmeogeotgae/env`의 `SERVER_IMAGE`와 같다.

### 5. Compose 띄우기
띄우기 전에 다른 서비스의 컨테이너를 적어 둔다.
```bash
docker ps --format '{{.Names}} {{.Status}}'
yak up -d
```
확인:
```bash
yak ps -a --format '{{.Service}} {{.Status}}'
curl -s http://127.0.0.1:8080/actuator/health
docker ps --format '{{.Names}} {{.Status}}'
```
기대 결과:
- `db`는 `Up … (healthy)`, `server`와 `nginx`는 `Up`이다. `tunnel`은 가짜 토큰이라 `Restarting`이고, 6단계를 마치면 `Up`이다.
- `{"status":"UP"}`이 나온다. 서버가 시작하는 동안에는 nginx가 502를 낸다.
- 다른 서비스의 컨테이너가 띄우기 전과 같이 떠 있다.

서버가 뜨지 않으면 `yak logs --tail 50 server`를 본다.

DB를 처음 만들다가 실패하면 계정이 없는 DB가 남아, 다시 띄워도 서버가 접속하지 못한다(`deploy/db/accounts.sh`). 처음 구축하는 중이라 회원의 데이터가 없는 경우에는 원인을 고치고 이 서비스의 볼륨을 지운 뒤 다시 띄운다.
```bash
yak down -v
yak up -d
```

### 6. Cloudflare
메뉴의 이름은 Cloudflare가 바꾸는 경우가 있다. 다르면 설정의 이름으로 찾는다.

1. 계정의 2단계 인증을 켠다. My Profile > Authentication > Two-Factor Authentication. 백업 코드를 비밀번호 관리자에 넣는다.
2. 도메인을 더한다. Domains > Onboard a domain에서 무료 요금제를 고른다. 도메인을 산 곳에서 DNSSEC이 켜져 있으면 끄고, 네임서버를 화면에 나온 것으로 바꾼다. Domains에서 상태가 `Active`가 될 때까지 기다린다(최대 24시간).
3. 터널을 만든다. Networking > Tunnels > Create a tunnel. 설치 명령은 실행하지 않는다. 터널의 Overview > Tunnel token에서 토큰을 복사해 비밀번호 관리자에 넣는다.
4. 맥미니의 토큰을 바꾼다. 첫 명령에 토큰을 붙여 넣고 Enter와 Ctrl-D를 누른 뒤, 다음 명령을 실행한다.
   ```bash
   cat > ~/yakmeogeotgae/secrets/tunnel_token
   ```
   ```bash
   yak up -d --no-deps --force-recreate tunnel
   ```
5. 터널에 주소를 잇는다. 터널의 Routes > Add route > Published application에서 Subdomain은 `api`, Domain은 `<도메인>`, Service URL은 `http://nginx:8080`이다. 경로는 비운다.
6. 도메인의 DNS > Records에서 `api`가 터널을 가리키고 Proxied인지 본다. 없으면 CNAME으로 만든다. Target은 `<터널 ID>.cfargotunnel.com`이다.
7. 아래 표를 설정한다.

| 메뉴 | 값 |
|---|---|
| Security rules > Create rule > Rate limiting rules | 이름 `limit-per-ip`. URI Path가 `/`로 시작하는 요청, IP마다 10초에 100번을 넘으면 Block, Duration 10초 |
| SSL/TLS > Edge Certificates > Always Use HTTPS | 켠다 |
| SSL/TLS > Edge Certificates > Minimum TLS Version | TLS 1.2 |
| Security > Settings > Bot Fight Mode | 끈다. 켜면 앱의 API 호출에 사람 확인이 끼어든다 |

확인:
```bash
yak ps -a --format '{{.Service}} {{.Status}}'
yak logs tunnel | grep 'Registered tunnel connection'
```
기대 결과: 네 컨테이너가 모두 `Up`이고, 연결의 기록이 나온다. 설정은 7단계에서 확인한다. IP 차단은 7단계를 마친 뒤에 켠다("차단 켜기").

### 7. 접속 확인
노트북에서 실행한다. IP 차단을 켠 뒤에는 예외 IP에서만 실행한다("예외 IP 적기"). 다른 IP에서 실행하면 그 IP가 차단된다. 앞의 확인이 뒤의 횟수에 들어가지 않게, 429를 받은 뒤에는 1분을 기다린다.
```bash
api=api.<도메인>
```

| 확인할 것 | 명령 | 기대 결과 |
|---|---|---|
| 접속 | `curl -si https://$api/actuator/health` | 200과 `{"status":"UP"}` |
| HTTPS로 옮김 | `curl -sI http://$api/actuator/health` | 301, `Location`은 `https`의 같은 주소 |
| 옛 TLS 거절 | `curl -sS --tlsv1.1 --tls-max 1.1 https://$api/actuator/health` | `alert protocol version` 오류 |
| 없는 경로 거절 | `curl -si https://$api/.env`, `curl -si https://$api/` | 둘 다 404. nginx의 접속 로그에 있다 |
| 접속 로그의 IP | `curl -4 -s -H 'X-Forwarded-For: 203.0.113.9' https://$api/actuator/health` | nginx의 접속 로그에 노트북의 공인 IP가 있고 `203.0.113.9`는 없다 |

노트북의 공인 IP는 `curl -4 -s https://1.1.1.1/cdn-cgi/trace | grep '^ip='`로, 접속 로그는 맥미니에서 `yak logs --no-log-prefix --since 5m nginx`로 본다.

로그인의 횟수 제한:
```bash
for i in {1..6}; do curl -s -o /dev/null -w '%{http_code}\n' -X POST -H 'Content-Type: application/json' -d '{}' https://$api/api/v1/auth/login; done
curl -s -X POST -H 'Content-Type: application/json' -d '{}' https://$api/api/v1/auth/login
```
기대 결과: 400이 다섯 번, 429가 한 번 나온다. 마지막 응답의 코드는 `DEFAULT_TOO_MANY_REQUESTS`다.

Cloudflare의 횟수 제한:
```bash
seq 300 | xargs -P 20 -I{} curl -s -o /dev/null -w '%{http_code}\n' https://$api/actuator/health | sort | uniq -c
sleep 15
curl -s -o /dev/null -w '%{http_code}\n' https://$api/actuator/health
```
기대 결과: 200과 429가 섞여 나오고, 15초 뒤에는 200이 나온다. Cloudflare가 횟수를 늦게 집계해, 100번을 넘긴 뒤에도 한동안 200이 나온다. 300번이 10초 안에 끝나지 않으면 `-P`의 수를 늘린다.

### 8. 재시동 확인
다른 서비스도 함께 멈춘다. 담당자가 정한 시각에 한다. 0시 앞뒤는 피한다("모든 값에 같은 것"). 아래 명령은 맥미니의 관리자 계정으로 실행한다.
```bash
sudo shutdown -r now
```
맥미니에 로그인하거나 명령을 실행하지 않고 5분을 기다린 뒤, 노트북에서 확인한다.
```bash
curl -si https://api.<도메인>/actuator/health
```
기대 결과: 200과 `{"status":"UP"}`이 나온다. 맥미니의 `yak ps`에 네 컨테이너가 `Up`이다. 확인한 뒤 DB 백업을 켠다("백업 켜기").

## 비밀 값 바꾸기
### 유출된 때
깃에 올라간 값은 커밋을 지워도 유출된 것으로 본다. 유출된 값에 맞는 줄을 먼저 하고, 아래의 순서로 값을 바꾼다. 맥미니의 계정이 뚫렸으면 운영과 개발 서버의 비밀 값을 모두 바꾸고(운영은 열하나, 개발 서버는 일곱), IP 차단의 API 키와 백업의 R2 키도 바꾼다.

| 유출된 값 | 먼저 할 일 |
|---|---|
| `tunnel_token` | Cloudflare에서 토큰을 바꾸고 옛 연결을 끊는다("tunnel_token"의 1). 바꿀 때까지 접속이 끊긴다 |
| `firebase_credentials` | Google Cloud에서 옛 키를 지운다. 바꿀 때까지 푸시가 가지 않는다 |
| `apple_private_key` | Apple 개발자 화면에서 옛 키를 지운다. 바꿀 때까지 탈퇴할 때 Apple 토큰을 해지하지 못한다 |
| `jwt_secret` | 바로 바꾼다. 가진 사람은 어느 회원의 토큰이든 만든다 |
| `grafana_admin_password` | 바로 바꾼다("로그와 지표 보기"의 "비밀번호 바꾸기"). Grafana는 맥미니 안에서만 열려 있다 |
| `loki_tls_key` | 바로 바꾼다("로그와 지표 보기"의 "인증서 바꾸기"). 맥미니의 컨테이너에서만 Loki와 Prometheus에 닿는다 |
| `discord_alert_webhook` | Discord에서 옛 웹훅을 지운다("장애 알림"의 "웹훅 주소 바꾸기"). 가진 사람은 운영 장애 채널에 글을 쓴다 |
| DB 비밀번호 셋 | 바로 바꾼다. DB는 서버 컨테이너의 주소에서 온 접속만 받는다 |
| IP 차단의 API 키 | 바로 바꾼다("API 키 바꾸기"). 가진 사람은 차단 목록을 지우거나 회원의 IP를 차단한다 |
| 백업의 R2 키 | 바로 바꾼다("R2 키 바꾸기"). 가진 사람은 암호화한 백업을 받고, 올린 지 7일이 지난 백업을 지운다. 푸는 키 없이는 열지 못한다 |
| 백업을 푸는 키 | 바로 바꾼다("암호화 키 바꾸기"). R2 키나 Cloudflare 계정도 가진 사람은 지난 30일의 백업을 연다 |

### 모든 값에 같은 것
- "셸을 열 때마다"를 먼저 실행한다.
- 새 값은 비밀번호 관리자의 원본에도 넣는다.
- 파일은 `>`로 덮어쓴다. 편집기나 `mv`로 파일을 바꾸면 떠 있는 컨테이너가 옛 파일을 계속 읽는 경우가 있다.
- 컨테이너는 값을 시작할 때 읽는다. 파일만 바꾸면 옛 값으로 계속 돈다.
- 서버를 다시 만드는 동안 요청이 실패한다. 그 사이가 예정 시각인 미복용 알림은 가지 않는다.
- 밤 11시 50분부터 0시 10분까지는 서버를 다시 만들지 않는다. 0시 0분 10초에 서버가 떠 있지 않으면 서버가 켜질 때까지 모든 회원의 그날 복용이 없다.

서버를 다시 만든 뒤의 확인:
```bash
yak ps -a --format '{{.Service}} {{.Status}}'
curl -s http://127.0.0.1:8080/actuator/health
```
기대 결과: `server`의 `Up` 시간이 방금부터이고 `{"status":"UP"}`이 나온다.

### DB 비밀번호 셋
| 파일 | DB의 계정 | 서버를 다시 만듦 |
|---|---|---|
| `db_app_password` | `yakmeogeotgae_app` | 예 |
| `db_migration_password` | `yakmeogeotgae_migrator` | 예 |
| `postgres_password` | `postgres` | 아니오 |

`db_app_password`의 예다. 다른 값은 파일과 계정의 이름을 표대로 바꾼다.
```bash
openssl rand -hex 32 > ~/yakmeogeotgae/secrets/db_app_password
yak exec -T db psql -U postgres -v ON_ERROR_STOP=1 <<'SQL'
\set password `cat /run/secrets/db_app_password`
ALTER ROLE yakmeogeotgae_app PASSWORD :'password';
SQL
yak up -d --no-deps --force-recreate server
```
기대 결과: `ALTER ROLE`이 나온다. 서버를 다시 만들었으면 위의 확인을 한다.

### 카카오와 Apple의 ID
비밀 값은 아니지만 같은 방법으로 바꾼다. `~/yakmeogeotgae/env`에서 아래 값을 고친다.

| 이름 | 값 |
|---|---|
| `KAKAO_APP_ID` | 카카오 앱 ID |
| `APPLE_CLIENT_IDS` | Apple ID 토큰의 대상으로 받을 앱 ID. 여럿이면 쉼표로 나눈다 |
| `APPLE_TEAM_ID` | Apple의 Team ID |
| `APPLE_KEY_ID` | `apple_private_key`의 Key ID |

가짜 값이 남아 있는지 본 뒤 서버를 다시 만든다. 가짜 값이 남아도 서버는 뜨고 `UP`이 나오지만, 그 로그인이 되지 않는다.
```bash
grep -nE 'placeholder|^KAKAO_APP_ID=1$' ~/yakmeogeotgae/env
yak up -d --no-deps --force-recreate server
```
기대 결과: 모두 실제 값이면 `grep`의 출력이 없다. 서버는 위의 확인과 같다.

### jwt_secret
모든 회원이 로그아웃되고, 다시 로그인해야 한다.
```bash
openssl rand -base64 48 > ~/yakmeogeotgae/secrets/jwt_secret
yak up -d --no-deps --force-recreate server
```
기대 결과: 위의 확인과 같다.

### apple_private_key
1. Apple 개발자 화면의 Certificates, Identifiers & Profiles > Keys에서 새 키를 만들고 `.p8` 파일을 받는다.
2. 파일의 내용을 붙여 넣고 Enter와 Ctrl-D를 누른다.
   ```bash
   cat > ~/yakmeogeotgae/secrets/apple_private_key
   ```
3. `~/yakmeogeotgae/env`의 `APPLE_KEY_ID`를 새 키의 ID로 고친다. 가짜 키를 처음 실제 키로 바꾸는 경우에는 `APPLE_CLIENT_IDS`와 `APPLE_TEAM_ID`도 고친다("카카오와 Apple의 ID").
4. 서버를 다시 만들고 위의 확인을 한다. 키를 읽지 못하면 서버가 뜨지 않는다.
   ```bash
   yak up -d --no-deps --force-recreate server
   ```
5. Apple 개발자 화면에서 옛 키를 지운다.

### firebase_credentials
1. Firebase 콘솔의 프로젝트 설정 > 서비스 계정에서 새 비공개 키를 만들고 JSON 파일을 받는다. 비밀번호 관리자에 있는 키를 넣는 경우에는 노트북에서 `(umask 077; pbpaste > <키 파일>)`을 터미널에 붙여 넣고, 비밀번호 관리자에서 키를 복사한 뒤 Enter를 누른다.
2. 노트북에서 키 파일이 맞는지 본다.
   ```bash
   jq -r .project_id <키 파일>
   ```
   기대 결과: Firebase 프로젝트의 ID가 나온다. 다르면 1을 다시 한다.

   키 파일을 보내고 원본과 비교한다. macOS의 터미널은 `cat`에 붙여 넣는 1,024자가 넘는 줄을 받지 못해, 붙여 넣으면 비밀 키가 빠진다.
   ```bash
   ssh <맥미니> 'umask 077; cat > ~/yakmeogeotgae/secrets/firebase_credentials' < <키 파일>
   ssh <맥미니> 'cat ~/yakmeogeotgae/secrets/firebase_credentials' | cmp - <키 파일> && echo same
   ```
   기대 결과: `same`이 나온다. 나오지 않으면 서버를 다시 만들지 않고 다시 보낸다.
3. 비밀번호 관리자에 없는 키이면 키 파일의 내용을 넣는다. 그 뒤 노트북에서 키 파일을 지우고 클립보드를 비운다.
   ```bash
   rm <키 파일>
   pbcopy < /dev/null
   ```
4. 서버를 다시 만들고 위의 확인을 한다. 키를 읽지 못하면 서버가 뜨지 않는다.
   ```bash
   yak up -d --no-deps --force-recreate server
   ```
5. Google Cloud 콘솔의 IAM > 서비스 계정 > 키에서 옛 키를 지운다.

### tunnel_token
1. Cloudflare의 Networking > Tunnels에서 터널을 고르고 Overview > Tunnel token > Rotate token을 누른다. 유출된 경우에는 Also disconnect existing replicas를 함께 고른다. 고르지 않으면 옛 토큰으로 이미 이어진 연결이 남는다.
2. 새 토큰을 붙여 넣고 Enter와 Ctrl-D를 누른 뒤, 터널을 다시 만든다.
   ```bash
   cat > ~/yakmeogeotgae/secrets/tunnel_token
   ```
   ```bash
   yak up -d --no-deps --force-recreate tunnel
   ```
3. 확인:
   ```bash
   yak logs tunnel | grep 'Registered tunnel connection'
   curl -si https://api.<도메인>/actuator/health
   ```
   기대 결과: 연결의 기록이 나오고, 200과 `{"status":"UP"}`이 나온다.

## 개발 서버
운영과 같은 맥미니에서 컨테이너, DB, 네트워크, 터널, 비밀 값을 나눠 돈다. DB를 백업하지 않는다.

### 셸을 열 때마다 (개발 서버)
위의 "셸을 열 때마다"를 실행하고 아래를 더한다. `yak`는 운영, `yakdev`는 개발 서버다.
```bash
yakdev() { docker compose --env-file ~/yakmeogeotgae/dev/env -f ~/yakmeogeotgae/dev/repo/deploy/dev/compose.yaml "$@"; }
```
확인 (3단계까지 마친 뒤):
```bash
yakdev config --format json | grep -m1 '"name"'
```
기대 결과: `"name": "yakmeogeotgae-dev"`가 나온다.

### 처음 구축 (개발 서버)
#### 1. 폴더와 저장소
```bash
mkdir -m 700 ~/yakmeogeotgae/dev ~/yakmeogeotgae/dev/secrets
git clone https://github.com/yakmeogeotgae/backend.git ~/yakmeogeotgae/dev/repo
```
확인:
```bash
git -C ~/yakmeogeotgae/dev/repo status -sb
```
기대 결과: `## develop...origin/develop` 한 줄이 나온다.

#### 2. 비밀 값 파일
운영의 파일을 복사하지 않고 새로 만든다.
```bash
cd ~/yakmeogeotgae/dev/secrets
for name in postgres_password db_app_password db_migration_password; do openssl rand -hex 32 > $name; done
openssl rand -base64 48 > jwt_secret
```

`apple_private_key`, `tunnel_token`과 가짜 `firebase_credentials`는 같은 셸에서 운영의 "2. 비밀 값 파일"에 있는 명령으로 만든다. 운영의 첫 블록은 실행하지 않는다. 운영의 폴더로 옮겨 운영의 비밀 값을 덮어쓴다. 명령마다 먼저 지금 폴더를 확인한다.
```bash
pwd
```
기대 결과: `/yakmeogeotgae/dev/secrets`로 끝난다. 다르면 멈춘다.

실제 `firebase_credentials`는 개발용 Firebase 프로젝트의 키다. 비밀번호 관리자에는 운영과 다른 항목으로 넣는다. 운영의 "firebase_credentials" 1부터 3까지로 넣고, 2의 `ssh` 명령은 노트북에서 아래의 것을 쓴다. 운영의 명령은 운영의 키를 덮어쓴다.
```bash
ssh <맥미니> 'umask 077; cat > ~/yakmeogeotgae/dev/secrets/firebase_credentials' < <키 파일>
ssh <맥미니> 'cat ~/yakmeogeotgae/dev/secrets/firebase_credentials' | cmp - <키 파일> && echo same
```

확인:
```bash
stat -f '%Lp %Su %z %N' ~/yakmeogeotgae/dev/secrets ~/yakmeogeotgae/dev/secrets/*
for file in ~/yakmeogeotgae/dev/secrets/*; do cmp -s $file ~/yakmeogeotgae/secrets/${file:t} && echo "운영과 같음: ${file:t}"; done
```
기대 결과: 폴더는 700, 파일 일곱은 600이고 크기가 0인 파일이 없다. `운영과 같음`이 나오지 않는다.

#### 3. 환경 변수 파일
서버 이미지와 카카오, Apple의 앱 ID, Team ID는 운영과 같은 값이라 운영의 파일을 복사해 고친다.
```bash
sed "s|^SECRETS_DIR=.*|SECRETS_DIR=$HOME/yakmeogeotgae/dev/secrets|" ~/yakmeogeotgae/env > ~/yakmeogeotgae/dev/env
```
`~/yakmeogeotgae/dev/env`의 `APPLE_KEY_ID`를 개발 서버의 `apple_private_key`의 Key ID로 고친다. 가짜 키인 경우에는 `placeholder`를 적는다.

확인:
```bash
stat -f '%Lp %Su %N' ~/yakmeogeotgae/dev/env
grep -E '^(SECRETS_DIR|APPLE_KEY_ID)=' ~/yakmeogeotgae/dev/env
yakdev config --quiet && echo ok
```
기대 결과: 600이고 주인은 서버 전용 사용자다. `SECRETS_DIR`은 `dev/secrets`로 끝난다. `ok`가 나온다.

#### 4. Compose 띄우기
```bash
docker ps --format '{{.Names}} {{.Status}}'
yakdev up -d
```
확인:
```bash
yakdev ps -a --format '{{.Service}} {{.Status}}'
curl -s http://127.0.0.1:8081/actuator/health
docker inspect $(yakdev ps -aq) --format '{{.Name}} {{.HostConfig.Memory}} {{.HostConfig.NanoCpus}}'
docker ps --format '{{.Names}} {{.Status}}'
```
기대 결과:
- `db`는 `Up … (healthy)`, `server`와 `nginx`는 `Up`이다. `tunnel`은 가짜 토큰이라 `Restarting`이고, 5단계를 마치면 `Up`이다.
- `{"status":"UP"}`이 나온다. 서버가 시작하는 동안에는 nginx가 502를 낸다.
- 네 컨테이너의 상한이 모두 0이 아니다. 앞의 수는 메모리의 바이트, 뒤의 수는 CPU 하나를 1000000000으로 센 값이다.
- 운영과 다른 서비스의 컨테이너가 띄우기 전과 같이 떠 있다.

DB를 처음 만들다가 실패한 경우에는 원인을 고치고 "DB 비우기"를 한다.

#### 5. Cloudflare
1. 운영의 "6. Cloudflare"의 3처럼 개발 서버의 터널을 새로 만들고, 토큰을 비밀번호 관리자에 넣는다. 운영의 터널에 주소를 더하지 않는다.
2. 맥미니의 토큰을 바꾼다. 첫 명령에 토큰을 붙여 넣고 Enter와 Ctrl-D를 누른 뒤, 다음 명령을 실행한다.
   ```bash
   cat > ~/yakmeogeotgae/dev/secrets/tunnel_token
   ```
   ```bash
   yakdev up -d --no-deps --force-recreate tunnel
   ```
3. 개발 서버의 터널에 주소를 잇는다. Routes > Add route > Published application에서 Subdomain은 `api-dev`, Domain은 `<도메인>`, Service URL은 `http://nginx:8080`이다. 경로는 비운다.
4. 도메인의 DNS > Records에서 `api-dev`가 개발 서버의 터널을 가리키고 Proxied인지 본다.

확인:
```bash
yakdev ps -a --format '{{.Service}} {{.Status}}'
yakdev logs tunnel | grep 'Registered tunnel connection'
```
기대 결과: 네 컨테이너가 모두 `Up`이고, 연결의 기록이 나온다.

#### 6. 접속 확인
노트북에서 실행한다. IP 차단을 켠 뒤에는 예외 IP에서만 실행한다("예외 IP 적기").
```bash
api=api.<도메인>
dev=api-dev.<도메인>
```

| 확인할 것 | 명령 | 기대 결과 |
|---|---|---|
| 접속 | `curl -4 -si https://$dev/actuator/health` | 200과 `{"status":"UP"}`. 개발 서버의 접속 로그에 노트북의 공인 IP가 있고, 운영의 접속 로그에는 이 요청이 없다 |
| 없는 경로 거절 | `curl -si https://$dev/.env` | 404 |
| 운영의 API 문서 거절 | `curl -si https://$api/swagger-ui/index.html`, `curl -si https://$api/v3/api-docs` | 둘 다 404 |
| 개발 서버의 API 문서 | 브라우저에서 `https://api-dev.<도메인>/swagger-ui/index.html`을 열고 API 하나를 실행한다 | API 목록이 보인다. 요청이 `https://api-dev.<도메인>`으로 가고 서버의 응답이 화면에 나온다 |

접속 로그는 맥미니에서 개발 서버는 `yakdev logs --no-log-prefix --since 5m nginx`로, 운영은 `yak logs --no-log-prefix --since 5m nginx`로 본다. 노트북의 공인 IP는 운영의 "7. 접속 확인"의 명령으로 본다.

### 멈추고 켜기
```bash
yakdev stop
```
확인:
```bash
yakdev ps -a --format '{{.Service}} {{.Status}}'
curl -s http://127.0.0.1:8080/actuator/health
```
기대 결과: 네 컨테이너가 모두 `Exited`다. 운영은 `{"status":"UP"}`이다. 멈춘 개발 서버는 맥미니를 다시 켜도 멈춰 있다.

```bash
yakdev up -d
```
확인:
```bash
curl -s http://127.0.0.1:8081/actuator/health
```
기대 결과: `{"status":"UP"}`이 나온다. 서버가 시작하는 동안에는 nginx가 502를 낸다. 데이터는 그대로다.

### 개발 서버의 배포
서버나 설정을 바꾼 PR을 `develop`에 병합하면 GitHub Actions(`.github/workflows/cd-dev.yml`)가 CI가 통과한 뒤 이미지를 GHCR에 올리고, 맥미니의 launchd가 5분마다 `yakdev-deploy --auto`로 새 버전을 배포한다. 새 버전이 90초 안에 `UP`이 되지 않으면 이전 버전으로 되돌린다. 결과는 Discord로 온다.

자동 배포는 밤 11시 50분부터 0시 10분까지, 서버 컨테이너를 멈췄을 때, 고정했을 때는 배포하지 않는다.

| 명령 | 하는 일 |
|---|---|
| `yakdev-deploy <SHA>` | 그 커밋의 버전을 배포한다. 고정 중이어도 배포한다 |
| `yakdev-deploy --pin` | 자동 배포를 쉬게 한다. 배포하는 중이면 끝날 때까지 기다린다 |
| `yakdev-deploy --unpin` | 자동 배포를 다시 켠다 |
| `yakdev-deploy --auto` | launchd가 쓴다. 사람은 5분을 기다리지 않을 때만 쓴다 |

#### 자동 배포 켜기
처음 한 번 한다.

1. Discord의 배포·개발 채널에서 웹훅을 만들고, 주소를 비밀번호 관리자와 GitHub 저장소의 Settings > Secrets and variables > Actions의 `DISCORD_DEPLOY_WEBHOOK_URL`에 넣는다.
2. 맥미니에도 넣는다. 둘째 명령에 주소를 붙여 넣고 Enter와 Ctrl-D를 누른다.
   ```bash
   mkdir -p -m 700 ~/yakmeogeotgae/dev/deploy
   ```
   ```bash
   cat > ~/yakmeogeotgae/dev/deploy/discord_webhook
   ```
   확인:
   ```bash
   stat -f '%Lp %N' ~/yakmeogeotgae/dev/deploy ~/yakmeogeotgae/dev/deploy/discord_webhook
   sed 's/.*/url = "&"/' ~/yakmeogeotgae/dev/deploy/discord_webhook | curl -s -o /dev/null -w '%{http_code}\n' -K - -H 'Content-Type: application/json' -d '{"content":"개발 서버의 배포 알림 시험"}'
   ```
   기대 결과: 폴더는 700, 파일은 600이다. `204`가 나오고 채널에 "개발 서버의 배포 알림 시험"이 온다. GitHub의 Actions secrets 목록에 `DISCORD_DEPLOY_WEBHOOK_URL`이 있고 바뀐 시각이 방금이다.
3. 첫 이미지가 올라간 뒤 GHCR의 패키지를 공개로 바꾼다. 조직의 Packages > `server` > Package settings > Change visibility에서 Public을 고른다. 다시 비공개로 바꾸지 못한다. Public을 고르지 못하면 조직의 Settings > Packages에서 공개 패키지를 허용한다.

   확인:
   ```bash
   curl -s -o /dev/null -w '%{http_code}\n' 'https://ghcr.io/token?scope=repository:yakmeogeotgae/server:pull'
   ```
   기대 결과: `200`이 나온다. 비공개이면 `403`이다.
4. 배포 스크립트와 launchd 설정을 설치한다. 스크립트가 바뀌었을 때도 이 명령으로 다시 설치한다. 자동 배포는 스크립트를 바꾸지 않는다.
   ```bash
   mkdir -p ~/.local/bin ~/Library/LaunchAgents
   git -C ~/yakmeogeotgae/dev/repo fetch -q origin develop
   git -C ~/yakmeogeotgae/dev/repo show origin/develop:deploy/dev/deploy.sh > ~/.local/bin/yakdev-deploy.new
   chmod 700 ~/.local/bin/yakdev-deploy.new
   mv ~/.local/bin/yakdev-deploy.new ~/.local/bin/yakdev-deploy
   git -C ~/yakmeogeotgae/dev/repo show origin/develop:deploy/dev/yakmeogeotgae-dev-deploy.plist > ~/Library/LaunchAgents/yakmeogeotgae-dev-deploy.plist
   ```
   확인:
   ```bash
   command -v yakdev-deploy
   git -C ~/yakmeogeotgae/dev/repo show origin/develop:deploy/dev/deploy.sh | cmp - ~/.local/bin/yakdev-deploy && echo same
   plutil -lint ~/Library/LaunchAgents/yakmeogeotgae-dev-deploy.plist
   ```
   기대 결과: `/.local/bin/yakdev-deploy`로 끝나는 경로, `same`, `OK`가 나온다. 경로가 나오지 않으면 `~/.zprofile`에 `export PATH="$HOME/.local/bin:$PATH"`를 더하고 셸을 새로 연다.
5. 마지막 이미지의 버전을 손으로 한 번 배포한다("손으로 배포하기").
6. launchd에 등록한다. launchd 설정이 바뀌었을 때는 아래의 명령 앞에 `yakdev-deploy --pin`과 `launchctl bootout gui/$(id -u)/yakmeogeotgae-dev-deploy`를, 뒤에 `yakdev-deploy --unpin`을 실행한다. 고정하지 않으면 도는 배포가 끊겨 확인하지 않은 버전이 남는다. 이미 고정되어 있었으면 풀지 않는다.
   ```bash
   launchctl bootstrap gui/$(id -u) ~/Library/LaunchAgents/yakmeogeotgae-dev-deploy.plist
   ```
   확인 (5분 뒤):
   ```bash
   launchctl print gui/$(id -u)/yakmeogeotgae-dev-deploy | grep -E 'runs =|last exit code'
   ```
   기대 결과: `runs`가 1 이상이고 `last exit code = 0`이다.

#### 손으로 배포하기
밤 11시 50분부터 0시 10분까지는 하지 않는다("모든 값에 같은 것"). 손으로 하는 배포는 시각을 보지 않는다. 시작한 배포는 Ctrl-C로 멈추지 않고, 확인과 되돌리기까지 마친다.

이미지가 있는 버전은 저장소의 Actions > CD (dev)에서 성공한 실행의 커밋이다. `<SHA>`는 40자를 모두 적는다.
```bash
yakdev-deploy <SHA>
```
확인:
```bash
docker inspect yakmeogeotgae-dev-server-1 --format '{{.Config.Image}} {{.State.Status}}'
grep '^SERVER_IMAGE=' ~/yakmeogeotgae/dev/env
curl -s http://127.0.0.1:8081/actuator/health
docker ps --format '{{.Names}} {{.Status}}'
```
기대 결과: `배포했다: <SHA>`가 나오고 Discord로 알림이 온다. 두 이미지의 태그가 `<SHA>`이고 `{"status":"UP"}`이 나온다. 운영과 다른 서비스의 컨테이너는 `Up` 시간이 배포 전부터다.

#### 버전을 지정해 되돌리기
고정하지 않으면 5분 안에 자동 배포가 마지막 버전으로 다시 바꾼다. 이미 적용한 마이그레이션은 되돌아가지 않아, 이전 버전이 뜨지 않는 경우가 있다. 그 경우에는 스크립트가 되돌리기 전의 버전으로 돌아간다.
```bash
yakdev-deploy --pin
yakdev-deploy <되돌릴 SHA>
```
확인: "손으로 배포하기"와 같다. 5분 뒤에도 `docker inspect`의 태그가 그대로다.

고친 버전이 `develop`에 병합되면 고정을 푼다.
```bash
yakdev-deploy --unpin
```
확인 (5분 뒤):
```bash
tail -5 ~/Library/Logs/yakmeogeotgae-dev-deploy.log
```
기대 결과: 마지막 줄이 `배포했다: <마지막 이미지의 SHA>`다.

#### 기록 보기
```bash
tail -50 ~/Library/Logs/yakmeogeotgae-dev-deploy.log
ls ~/yakmeogeotgae/dev/deploy
```
기대 결과: 배포마다 `배포한다`와 `배포했다` 또는 `되돌렸다`가 있다. 할 일이 없는 확인은 기록하지 않는다. 고정 중이면 `pinned`가 있다. `failed`는 되돌린 SHA의 목록이고, 자동 배포는 그 SHA를 다시 배포하지 않는다.

병합했는데 10분이 지나도 배포되지 않고 알림도 없으면 아래를 차례로 본다.

| 볼 것 | 뜻 |
|---|---|
| 저장소의 Actions > CD (dev) | 그 커밋의 실행이 없으면 서버나 설정을 바꾸지 않은 PR이다 |
| 기록의 `GitHub에 마지막 빌드를 묻지 못했다` | 5분마다 다시 묻는다. 계속 나오면 맥미니의 인터넷과 GitHub의 상태를 본다 |
| `pinned` | 고정 중이다 |
| `yakdev ps -a` | 서버가 `Exited`나 `Created`면 자동 배포가 쉰다 |
| 위의 `launchctl print` | 출력이 없으면 등록되지 않았다 |

#### 알림을 받았을 때
| 알림 | 할 일 |
|---|---|
| 배포했습니다 | 없다 |
| 되돌렸습니다 | 개발 서버는 이전 버전으로 돈다. 기록의 `뜨지 않았다` 아래에 그 버전의 서버와, 설정이 바뀐 nginx나 DB의 마지막 로그가 50줄씩 있다. 원인을 고친 PR을 병합한다. 코드가 아니라 맥미니의 문제였으면 "손으로 배포하기"로 같은 SHA를 다시 배포한다 |
| 개발 서버가 멈춰 있습니다 | `yakdev ps -a`와 `yakdev logs --tail 50 server db`를 본다. 마이그레이션이 원인이면 고친 PR을 병합하거나 "DB 비우기"를 한다. 서버가 `Created`면 자동 배포가 쉬므로, 고친 버전을 "손으로 배포하기"로 배포한다 |
| 이미지를 받지 못했습니다 | 같은 SHA로는 한 번만 온다. 자동 배포가 5분마다 다시 받는다. 기록의 오류와 패키지가 공개인지("자동 배포 켜기"의 3) 본다 |
| CI가 실패했거나 이미지를 만들지 못했습니다 | 알림의 주소에서 실패한 단계를 본다. GitHub의 문제였으면 Re-run failed jobs를 누른다 |

#### 웹훅 주소 바꾸기
주소를 아는 사람은 채널에 글을 쓴다. 유출되면 Discord에서 옛 웹훅을 먼저 지운다. 새 웹훅으로 "자동 배포 켜기"의 1과 2를 다시 한다.

확인: 2의 확인과 같다.

### DB 비우기
개발 서버의 데이터가 모두 지워지고 되돌리지 못한다. 먼저 자동 배포를 고정하고, 지울 대상이 개발 서버인지 확인한다. 이미 고정되어 있었으면 끝난 뒤에 풀지 않는다.
```bash
ls ~/yakmeogeotgae/dev/deploy/pinned
yakdev-deploy --pin
```
기대 결과: 고정되어 있지 않았으면 `No such file or directory`가 나온다. 둘째 명령은 `고정했다`로 시작하는 줄을 낸다.
```bash
yakdev config --format json | grep -m1 '"name"'
docker volume ls -q | grep 'yakmeogeotgae.*db-data'
```
기대 결과: 첫 줄이 `"name": "yakmeogeotgae-dev"`다. 볼륨은 운영의 `yakmeogeotgae_db-data`와 개발 서버의 `yakmeogeotgae-dev_db-data`다. 첫 줄이 다르면 멈춘다.
```bash
yakdev down -v
docker volume ls -q | grep 'yakmeogeotgae.*db-data'
yakdev up -d
```
기대 결과: 지운 뒤에 `yakmeogeotgae_db-data`만 남는다. 네트워크 `yakmeogeotgae-dev_metrics`는 수집기의 Alloy가 쓰고 있어 `Resource is still in use`가 나오고 남는다. 다시 띄우면 그 네트워크를 그대로 쓴다.

확인:
```bash
curl -s http://127.0.0.1:8081/actuator/health
yakdev exec -T db psql -U postgres -d yakmeogeotgae -Atc 'select count(*) from member' < /dev/null
curl -s http://127.0.0.1:8080/actuator/health
```
기대 결과: 두 서버가 모두 `{"status":"UP"}`이고, 개발 서버의 회원은 `0`이다. 서버가 시작하는 동안에는 nginx가 502를 내고 `member`가 없다는 오류가 난다. `< /dev/null`이 없으면 함께 붙여 넣은 다음 줄이 실행되지 않는다.

이 절차에서 고정했으면 푼다.
```bash
yakdev-deploy --unpin
```
기대 결과: `고정을 풀었다`로 시작하는 줄이 나온다.

### 비밀 값 바꾸기 (개발 서버)
운영의 "비밀 값 바꾸기"를 따르고 아래만 바꾼다. 명령을 실행하기 전에 표의 왼쪽 값이 남지 않았는지 본다. 남으면 운영의 비밀 값을 덮어쓴다.

| 운영 | 개발 서버 |
|---|---|
| `yak` | `yakdev` |
| `~/yakmeogeotgae/secrets/` | `~/yakmeogeotgae/dev/secrets/` |
| `~/yakmeogeotgae/env` | `~/yakmeogeotgae/dev/env` |
| `http://127.0.0.1:8080` | `http://127.0.0.1:8081` |
| `https://api.<도메인>` | `https://api-dev.<도메인>` |
| Firebase 프로젝트 | 개발용 Firebase 프로젝트 |
| 터널 | 개발 서버의 터널 |

카카오 앱 ID와 Apple의 앱 ID, Team ID는 운영과 같은 값이라, 바꿀 때 두 파일을 함께 고치고 두 서버를 다시 만든다.

확인: 서버를 다시 만든 뒤의 확인을 `yakdev`와 `8081`로 하고, "2. 비밀 값 파일"의 비교 명령을 실행한다.

기대 결과: `server`의 `Up` 시간이 방금부터이고 `{"status":"UP"}`이 나온다. `운영과 같음`이 나오지 않는다.

## 로그와 지표 보기
Loki가 운영과 개발 서버의 로그를 함께 보관하고, Grafana로 찾는다. nginx의 로그는 92일, 서버의 로그는 30일이 지나면 지워진다. DB와 터널의 로그는 모으지 않아 `yak logs`로 본다.

Prometheus가 운영과 개발 서버, 이 서비스의 컨테이너, 맥미니의 지표를 30일 보관하고, Grafana의 화면 `서버`로 본다. 서버의 지표는 Alloy가 30초마다 읽는다. 컨테이너와 맥미니의 지표는 맥미니의 launchd가 1분마다 `yak-metrics`로 재서 `~/yakmeogeotgae/metrics`에 적고, Alloy가 그 파일을 읽는다.

"셸을 열 때마다"를 실행하고 아래를 더한다. `yakmon`은 수집기다.
```bash
yakmon() { docker compose --env-file ~/yakmeogeotgae/env -f ~/yakmeogeotgae/repo/deploy/monitoring/compose.yaml "$@"; }
```

### 처음 띄우기
운영과 개발 서버를 먼저 띄운다. 두 서버의 Compose가 수집기가 쓰는 지표의 네트워크를 만든다. "지표 스크립트 설치하기"와 "장애 알림"의 "알림 켜기"의 1과 2도 먼저 한다. 웹훅 주소의 파일이 없으면 수집기가 뜨지 않는다("설정을 바꿨을 때").

저장소를 최신으로 받고, Grafana의 비밀번호와 Loki의 인증서를 만들고, 지표 파일의 폴더를 환경 변수 파일에 적은 뒤 띄운다. 비밀번호는 비밀번호 관리자에 넣는다. 인증서는 잃으면 새로 만들면 되어 넣지 않는다. `umask 022`가 없으면 새로 받은 설정 파일이 600이 된다. 폴더를 받은 뒤 운영 서버를 다시 만들 때는 먼저 "지표 켜기"의 3으로 이미지를 폴더와 같은 커밋으로 바꾼다.
```bash
(umask 022 && git -C ~/yakmeogeotgae/repo pull --ff-only)
openssl rand -hex 32 > ~/yakmeogeotgae/secrets/grafana_admin_password
openssl req -x509 -newkey rsa:3072 -nodes -days 3650 -subj /CN=loki \
  -addext subjectAltName=DNS:loki -addext extendedKeyUsage=serverAuth,clientAuth \
  -keyout ~/yakmeogeotgae/secrets/loki_tls_key -out ~/yakmeogeotgae/secrets/loki_tls_cert
echo "HOST_METRICS_DIR=$HOME/yakmeogeotgae/metrics" >> ~/yakmeogeotgae/env
docker ps --format '{{.Names}} {{.Status}}'
yakmon up -d
```
확인:
```bash
stat -f '%Lp %Su %z %N' ~/yakmeogeotgae/secrets/{grafana_admin_password,loki_tls_cert,loki_tls_key}
yakmon ps -a --format '{{.Service}} {{.Status}}'
curl -s http://127.0.0.1:8082/api/health
docker ps --format '{{.Names}} {{.Status}}'
```
기대 결과:
- 파일 셋은 600이고 주인은 서버 전용 사용자다. 크기가 0이 아니다.
- `loki`, `prometheus`, `alloy`, `grafana`가 모두 `Up`이다. 1분 뒤에도 `Restarting`이 아니다.
- `"database": "ok"`가 있는 JSON이 나온다.
- 운영, 개발 서버와 다른 서비스의 컨테이너가 띄우기 전과 같이 떠 있다.

`network yakmeogeotgae_metrics declared as external, but could not be found`처럼 나오면 그 서버를 지표의 네트워크가 생기기 전에 만든 것이다. "지표 켜기"의 2와 3을 한다.

서버와 nginx의 로그, 지표가 들어오는지는 "노트북에서 접속하기"의 확인으로 본다.

### 지표 켜기
지표가 없던 때에 수집기를 띄운 맥미니에서 한 번 한다. `develop`에 지표를 더한 뒤에 한다. 운영 서버는 3에서 이미지를 바꿔 지표를 연 버전으로 다시 만든다. 개발 서버는 자동 배포가 지표를 연 버전으로 다시 만든다.

1. "지표 스크립트 설치하기"를 한다.
2. 개발 서버가 지표의 네트워크에 있는지 본다.
   ```bash
   docker inspect yakmeogeotgae-dev-server-1 --format '{{range $name, $_ := .NetworkSettings.Networks}}{{$name}} {{end}}'
   ```
   기대 결과: `yakmeogeotgae-dev_metrics`가 있다. 없으면 자동 배포가 아직 돌지 않은 것이다. "개발 서버의 배포"의 "기록 보기"로 배포를 확인하고, 5분 뒤에 다시 본다.
3. 운영의 이미지를 바꾸고 서버를 다시 만든다. 이미지와 저장소의 폴더는 같은 커밋으로 맞춘다. DB의 주소가 이미지 안에 있어, 폴더만 최신이고 이미지가 그보다 앞이면 서버가 시작하지 못하는 경우가 있다.

   먼저 "4. 서버 이미지"로 최신 `develop`의 이미지를 맥미니에 보낸다. 그다음 맥미니에서 폴더를 받고 이미지가 있는지 본다.
   ```bash
   (umask 022 && git -C ~/yakmeogeotgae/repo pull --ff-only)
   image=yakmeogeotgae-server:$(git -C ~/yakmeogeotgae/repo rev-parse HEAD)
   docker image inspect $image --format ok
   ```
   기대 결과: `ok`가 나온다. 나오지 않으면 이미지를 만든 뒤에 `develop`이 바뀐 것이다. 이미지를 다시 보내고 여기부터 다시 한다.

   서버를 다시 만든다. 다시 만드는 동안 요청이 실패한다. "모든 값에 같은 것"의 시각을 피한다.
   ```bash
   sed -i '' "s|^SERVER_IMAGE=.*|SERVER_IMAGE=$image|" ~/yakmeogeotgae/env
   yak up -d
   docker inspect yakmeogeotgae-server-1 --format '{{range $name, $_ := .NetworkSettings.Networks}}{{$name}} {{end}}'
   curl -s http://127.0.0.1:8080/actuator/health
   ```
   기대 결과: `yakmeogeotgae_metrics`가 있고 `{"status":"UP"}`이 나온다.
4. 지표 파일의 폴더를 환경 변수 파일에 적고 수집기를 다시 만든다. 다시 만드는 동안의 로그는 다시 켠 뒤에 들어온다. 먼저 "설정을 바꿨을 때"의 `stat`으로 수집기가 읽는 비밀 값 파일 넷이 있는지 본다. `discord_alert_webhook`이 없으면 "장애 알림"의 "알림 켜기"의 1과 2를 먼저 한다.
   ```bash
   echo "HOST_METRICS_DIR=$HOME/yakmeogeotgae/metrics" >> ~/yakmeogeotgae/env
   yakmon up -d --force-recreate
   ```
   확인: "처음 띄우기"의 확인과 같다.

### 지표 스크립트 설치하기
스크립트가 바뀌었을 때도 이 명령으로 다시 설치한다. 배포와 수집기의 "설정을 바꿨을 때"는 스크립트를 바꾸지 않는다. "셸을 열 때마다"를 먼저 실행한다.
```bash
mkdir -p -m 700 ~/yakmeogeotgae/metrics
mkdir -p ~/.local/bin ~/Library/LaunchAgents
git -C ~/yakmeogeotgae/repo fetch -q origin develop
git -C ~/yakmeogeotgae/repo show origin/develop:deploy/monitoring/host-metrics.sh > ~/.local/bin/yak-metrics.new
chmod 700 ~/.local/bin/yak-metrics.new
mv ~/.local/bin/yak-metrics.new ~/.local/bin/yak-metrics
git -C ~/yakmeogeotgae/repo show origin/develop:deploy/monitoring/yakmeogeotgae-metrics.plist > ~/Library/LaunchAgents/yakmeogeotgae-metrics.plist
```
확인:
```bash
git -C ~/yakmeogeotgae/repo show origin/develop:deploy/monitoring/host-metrics.sh | cmp - ~/.local/bin/yak-metrics && echo same
plutil -lint ~/Library/LaunchAgents/yakmeogeotgae-metrics.plist
```
기대 결과: `same`과 `OK`가 나온다.

launchd에 등록한다. launchd 설정이 바뀌었을 때는 먼저 "지표 스크립트 멈추기"를 한다.
```bash
launchctl bootstrap gui/$(id -u) ~/Library/LaunchAgents/yakmeogeotgae-metrics.plist
```
확인 (2분 뒤):
```bash
launchctl print gui/$(id -u)/yakmeogeotgae-metrics | grep -E 'runs =|last exit code'
cat ~/yakmeogeotgae/metrics/host.prom
```
기대 결과: `runs`가 1 이상이고 `last exit code = 0`이다. `yak_host_`로 시작하는 줄이 다섯이고, 떠 있는 운영과 개발 서버의 `server`, `nginx`, `db`, `tunnel`마다 `yak_container_`로 시작하는 줄이 셋이다. 다른 서비스의 컨테이너는 없다.

### 지표 스크립트 멈추기
멈춰도 마지막으로 적은 컨테이너와 맥미니의 값이 화면에 그대로 이어진다. 화면에서 빼려면 `~/yakmeogeotgae/metrics/host.prom`을 지운다. 다시 켜는 명령은 "지표 스크립트 설치하기"의 `launchctl bootstrap`이다.
```bash
launchctl bootout gui/$(id -u)/yakmeogeotgae-metrics
```
확인: "지표 스크립트 설치하기"의 `launchctl print`가 `Could not find service`를 낸다.

### 노트북에서 접속하기
노트북에서 실행하고, 로그를 보는 동안 SSH를 끊지 않는다.
```bash
ssh -L 8082:127.0.0.1:8082 <맥미니>
```
브라우저에서 `http://localhost:8082`를 열고 사용자 `admin`과 비밀번호 관리자의 비밀번호로 로그인한다. 왼쪽 메뉴의 Explore에서 데이터 소스가 `Loki`인지 보고, 오른쪽의 Builder를 Code로 바꿔 조회를 적고 Run query를 누른다.

| 라벨 | 값 |
|---|---|
| `env` | `prod`(운영), `dev`(개발 서버) |
| `service` | `server`, `nginx` |

확인: 아래의 조회에 방금 부른 `/actuator/health`가 나온다.
```
{env="prod", service="nginx"}
```

지표는 왼쪽 메뉴의 Dashboards에서 `서버`를 연다. 맨 위의 `서버`에서 운영과 개발 서버를 고르고, `경로`에서 볼 API를 고른다. 화면은 요청, 서버, DB 연결, 컨테이너, 맥미니의 순서다. 맥미니의 값은 어느 서버를 골라도 같다. 화면에서 고친 것은 저장되지 않는다. 바꾸려면 `deploy/monitoring/grafana/dashboards/server.json`을 고친다.

확인: 운영을 고르면 "요청 수"에 `GET /actuator/health`가 있고, "컨테이너 메모리"에 `server`, `nginx`, `db`, `tunnel`과 그 상한이 있고, 맥미니의 메모리, CPU, 디스크에 값이 있다.

### 추적 id로 찾기
서버의 로그는 `시각 [레벨] [추적 id] [스레드]`로 시작한다. 오른쪽 위에서 찾을 기간을 고르고, 아래의 조회를 차례로 실행한다. 첫째로 오류를 찾아 추적 id를 복사하고, 둘째로 그 요청의 로그를 모두 본다.
```
{env="prod", service="server"} |= "[ERROR]"
```
```
{env="prod", service="server"} |= "<추적 id>"
```
기대 결과: 그 추적 id의 로그가 나온다. 스택 트레이스는 로그 한 건 안에 있다.

nginx의 접속 로그에는 추적 id가 없다. 같은 시각의 로그를 경로로 찾는다.
```
{env="prod", service="nginx"} | json | path="<경로>"
```

### 비밀번호 바꾸기
Grafana의 화면에서 바꾼 비밀번호는 컨테이너를 다시 만들면 파일의 것으로 돌아간다. 파일을 바꾸고 다시 만든다. 새 값은 비밀번호 관리자에도 넣는다.
```bash
openssl rand -hex 32 > ~/yakmeogeotgae/secrets/grafana_admin_password
yakmon up -d --no-deps --force-recreate grafana
```
확인: 옛 비밀번호로는 로그인되지 않고, 새 비밀번호로 로그인된다. 전의 로그가 그대로 보인다.

### 인증서 바꾸기
인증서는 만든 날부터 10년 동안 쓴다. 끝나는 날은 아래로 본다.
```bash
openssl x509 -noout -enddate -in ~/yakmeogeotgae/secrets/loki_tls_cert
```
Loki, Prometheus, Alloy, Grafana가 이 인증서를 함께 쓴다. Alloy를 먼저 멈추고 바꾼다. 멈추지 않으면 바꾸는 몇 초의 로그를 잃는 경우가 있다. 먼저 "설정을 바꿨을 때"의 `stat`으로 `discord_alert_webhook`이 있는지 본다. 없으면 수집기가 멈춘 채 남는다.
```bash
yakmon stop alloy
openssl req -x509 -newkey rsa:3072 -nodes -days 3650 -subj /CN=loki \
  -addext subjectAltName=DNS:loki -addext extendedKeyUsage=serverAuth,clientAuth \
  -keyout ~/yakmeogeotgae/secrets/loki_tls_key -out ~/yakmeogeotgae/secrets/loki_tls_cert
yakmon up -d --force-recreate
```
확인: 위의 명령에 나온 날이 10년 뒤이고, Grafana에 전의 로그와 새 로그가 모두 보인다. 화면 `서버`에도 바꾸기 전과 뒤의 지표가 모두 보인다.

### 설정을 바꿨을 때
`deploy/monitoring/`의 파일이 바뀌면 받아서 컨테이너를 다시 만든다. 다시 만드는 동안의 로그와 지표는 다시 켠 뒤에 들어온다. Grafana는 끝나지 않은 장애를 다시 알린다("장애 알림"). `host-metrics.sh`나 `yakmeogeotgae-metrics.plist`가 바뀌었으면 "지표 스크립트 설치하기"도 한다. 폴더를 받은 뒤 운영 서버를 다시 만들 때는 먼저 "지표 켜기"의 3으로 이미지를 폴더와 같은 커밋으로 바꾼다.
```bash
(umask 022 && git -C ~/yakmeogeotgae/repo pull --ff-only)
stat -f '%Lp %z %N' ~/yakmeogeotgae/secrets/{grafana_admin_password,loki_tls_cert,loki_tls_key,discord_alert_webhook}
```
기대 결과: 수집기가 읽는 비밀 값 파일 넷이 모두 나온다. 없는 파일이 있으면 만든 뒤에 아래를 실행한다. 파일이 없이 다시 만들면 Grafana가 만들어지지 않고 Loki와 Prometheus가 멈춘 채 남는다. 그렇게 됐으면 파일을 만들고 아래를 다시 실행한다.
```bash
yakmon up -d --force-recreate
```
확인: "처음 띄우기"의 확인과 같다.

### 로그가 들어오지 않을 때
`loki`가 `Up`이 아니면 원인을 고치고 `loki`만 먼저 켠다. `alloy`는 다시 시작하거나 다시 만들지 않는다. Loki가 멈춘 채 Alloy가 다시 시작하면 그동안의 로그가 Loki에 들어오지 않는다.
```bash
yakmon up -d --no-deps loki
```
확인: `yakmon ps -a`에서 `loki`가 `Up`이고, Grafana에 멈춘 동안의 로그가 있다. 밀린 로그는 길게는 5분 뒤에 들어온다.

원인을 모르면 아래를 차례로 본다.
```bash
yakmon ps -a --format '{{.Service}} {{.Status}}'
yakmon logs --since 1h alloy loki | grep -E 'level=(warn|error)' | tail -20
docker inspect yakmeogeotgae-{server,nginx}-1 yakmeogeotgae-dev-{server,nginx}-1 --format '{{.Name}} {{.HostConfig.LogConfig.Config}}'
```
기대 결과: `loki`와 `alloy`가 `Up`이고, 셋째 명령의 네 줄에 모두 `tag:{{.Name}}`이 있다. 없으면 이름표를 붙이기 전에 만든 컨테이너라 "모든 값에 같은 것"의 시각을 피해 운영은 `yak up -d`, 개발 서버는 `yakdev up -d`로 다시 만든다. 그동안의 로그는 `yak logs`와 `yakdev logs`로 본다. 서버와 nginx마다 3MB까지만 남는다.

### 지표가 들어오지 않을 때
`prometheus`가 `Up`이 아니면 원인을 고치고 `prometheus`만 먼저 켠다. `alloy`는 다시 시작하거나 다시 만들지 않는다. Alloy는 보내지 못한 지표를 볼륨에 두고 다시 보내는데, Prometheus가 멈춘 채 Alloy를 다시 만들면 그동안의 지표가 들어오지 않는 경우가 있다.
```bash
yakmon up -d --no-deps prometheus
```
확인: `yakmon ps -a`에서 `prometheus`가 `Up`이고, 화면 `서버`에 값이 다시 나온다.

원인을 모르면 아래를 차례로 본다.
```bash
yakmon ps -a --format '{{.Service}} {{.Status}}'
yakmon logs --since 1h alloy prometheus | grep -E 'level=(warn|error)' | tail -20
docker inspect yakmeogeotgae-server-1 yakmeogeotgae-dev-server-1 --format '{{.Name}} {{range $name, $_ := .NetworkSettings.Networks}}{{$name}} {{end}}'
launchctl print gui/$(id -u)/yakmeogeotgae-metrics | grep -E 'runs =|last exit code'
stat -f '%Sm %N' ~/yakmeogeotgae/metrics/host.prom
tail -20 ~/Library/Logs/yakmeogeotgae-metrics.log
```
기대 결과:
- `prometheus`와 `alloy`가 `Up`이다.
- 셋째 명령의 두 줄에 `yakmeogeotgae_metrics`와 `yakmeogeotgae-dev_metrics`가 하나씩 있다. 없으면 그 서버를 "지표 켜기"의 2나 3으로 다시 만든다.
- `last exit code = 0`이고, 파일을 고친 시각이 1분 안이다. 아니면 기록의 마지막 줄에 원인이 있다. `컨테이너의 지표를 읽지 못했다`는 Docker가 멈춘 것이다.

서버의 지표만 없으면 Grafana의 Explore에서 데이터 소스를 `Prometheus`로 바꾸고 아래를 조회한다.
```
up{job="server"}
```
기대 결과: `env`마다 1이다. 0이면 Alloy가 그 서버의 `/actuator/prometheus`를 읽지 못한 것이다. 서버가 떠 있고 네트워크가 맞으면 서버의 이미지가 지표를 연 버전보다 앞이다.

## 장애 알림
Grafana가 1분마다 알림 규칙으로 운영의 장애를 찾아 Discord의 운영 장애 채널로 알린다. 맥미니의 전기나 인터넷이 끊긴 것은 밖의 UptimeRobot이 5분마다 `https://api.<도메인>/actuator/health`를 불러 찾는다. 개발 서버의 장애는 알리지 않는다. 개발 서버의 배포 결과는 배포·개발 채널로 온다("개발 서버의 배포").

- 끝나지 않은 장애는 4시간마다 다시 온다. 끝나면 "✅ 해결"이 온다. "서버의 오류", "푸시 실패", "알림 규칙을 확인하지 못함"은 해결을 알리지 않는다.
- 알림에는 제목, 무슨 일인지, 시작한 시각(한국 시간), 할 일이 있다. "서버의 오류"에는 오류가 난 클래스의 이름과 건수가 있다. 로그의 메시지는 없다.
- 로그와 화면은 Grafana에서 본다. 알림 아래의 "Grafana 열기"도 노트북에서 SSH를 연 뒤에만 열린다("노트북에서 접속하기").
- 규칙, 보낼 곳, 메시지는 `deploy/monitoring/grafana/alerting/`에 있다. Grafana의 화면에서 고친 것은 Grafana를 다시 만들면 사라진다.
- Grafana를 다시 만들면 끝나지 않은 장애를 다시 알린다. 다시 만든 뒤 1분이 지나야 알림을 보낸다.
- Grafana가 멈추면 맥미니 안의 장애는 알림이 오지 않는다. 서버가 멈춘 것은 UptimeRobot이 알린다.
- 배포나 점검으로 운영 서버를 2분 넘게 멈추면 "서버가 답하지 않음"이 온다.
- 운영 서버가 멈추면 걸려 있던 스케줄 작업의 알림("복용 알림의 확인이 멈춤", "처방의 종료가 멈춤", "오늘의 복용이 생기지 않음")은 해결로 온다. 서버가 켜진 뒤에도 끝나지 않았으면 다시 온다.

아래의 `yakmon`은 "로그와 지표 보기"의 함수다.

### 알림 켜기
처음 한 번 한다. "셸을 열 때마다"를 먼저 실행한다.

1. Discord의 운영 장애 채널에서 웹훅을 만들고, 주소를 비밀번호 관리자에 넣는다. 배포·개발 채널의 웹훅과 다른 것이다.
2. 맥미니에 넣는다. 첫 명령에 주소를 붙여 넣고 Enter와 Ctrl-D를 누른다.
   ```bash
   cat > ~/yakmeogeotgae/secrets/discord_alert_webhook
   ```
   확인:
   ```bash
   stat -f '%Lp %N' ~/yakmeogeotgae/secrets/discord_alert_webhook
   sed 's/.*/url = "&"/' ~/yakmeogeotgae/secrets/discord_alert_webhook | curl -s -o /dev/null -w '%{http_code}\n' -K - -H 'Content-Type: application/json' -d '{"content":"운영 장애 알림 시험"}'
   ```
   기대 결과: 파일은 600이다. `204`가 나오고 채널에 "운영 장애 알림 시험"이 온다.
3. 백업 스크립트를 다시 설치하고 손으로 한 번 백업한다("백업과 복구"의 "백업 켜기"의 7과 8). 다시 설치한 스크립트가 성공한 시각을 지표로 적는다. 이 지표가 없으면 "백업이 멈춤"이 온다.

   확인:
   ```bash
   cat ~/yakmeogeotgae/metrics/backup.prom
   ```
   기대 결과: `yak_backup_last_success_timestamp_seconds`와 방금의 시각(초)이 한 줄 나온다.
4. 2와 3을 마친 뒤에 저장소를 받고 수집기를 다시 만든다("로그와 지표 보기"의 "설정을 바꿨을 때").

   확인 (1분 뒤):
   ```bash
   printf 'user = "admin:%s"\n' "$(cat ~/yakmeogeotgae/secrets/grafana_admin_password)" | curl -s -K - http://127.0.0.1:8082/api/prometheus/grafana/api/v1/rules | jq -r '.data.groups[].rules[] | "\(.state) \(.health) \(.name)"'
   ```
   기대 결과: 규칙 열둘이 `inactive ok`로 시작한다. `pending`이나 `firing`인 규칙은 지금 걸린 장애다. `error`인 규칙은 조회에 실패한 것이라 "로그가 들어오지 않을 때"와 "지표가 들어오지 않을 때"를 본다.
5. "시험하기"를 한다.
6. "UptimeRobot"을 한다.

### 시험하기
운영 서버의 로그에 `ERROR` 한 줄을 적는다. 회원의 요청은 바뀌지 않는다.
```bash
docker exec yakmeogeotgae-server-1 sh -c 'echo "$(date "+%Y-%m-%d %H:%M:%S.000") [ERROR] [SYSTEM] [runbook] runbook.AlertTest - 장애 알림 시험" > /proc/1/fd/1'
```
기대 결과: 2분 안에 채널에 "🚨 서버의 오류"가 오고, `AlertTest`에서 `ERROR` 로그 1건이라고 적혀 있다. 해결은 오지 않는다.

해결의 알림까지 보려면 지표 스크립트를 멈췄다 켠다. 멈춘 동안 화면 `서버`의 컨테이너와 맥미니의 값이 멈춘다.
```bash
launchctl bootout gui/$(id -u)/yakmeogeotgae-metrics
```
기대 결과: 8분 안에 "🚨 지표 스크립트가 멈춤"이 온다.
```bash
launchctl bootstrap gui/$(id -u) ~/Library/LaunchAgents/yakmeogeotgae-metrics.plist
```
기대 결과: 10분 안에 "✅ 해결: 지표 스크립트가 멈춤"이 온다. 해결은 묶음을 다시 보는 5분마다 보낸다.

### 알림마다 할 일
알림의 제목이 아래의 이름이다. 로그와 화면은 "노트북에서 접속하기"로 Grafana를 열어 본다. 서버를 다시 만들 때는 "모든 값에 같은 것"의 시각을 피한다.

| 알림 | 뜻 | 할 일 |
|---|---|---|
| 서버가 답하지 않음 | 수집기가 운영 서버의 지표를 2분 동안 읽지 못했다 | `yak ps -a`와 `curl -s http://127.0.0.1:8080/actuator/health`를 본다. 서버가 `Up`이 아니면 `yak logs --tail 50 server db`로 원인을 보고 `yak up -d`로 켠다. `{"status":"UP"}`이 나오면 수집기가 멈춘 것이다("지표가 들어오지 않을 때"). 수집을 되살린 뒤 멈춘 동안의 `ERROR`를 "추적 id로 찾기"의 첫 조회로 본다. 5분 넘게 늦게 들어온 로그는 알리지 않는다 |
| 서버의 오류 | 운영 서버가 `ERROR` 로그를 남겼다. API의 500과 스케줄 작업의 예외가 여기에 든다. 알림에 오류가 난 클래스와 그때까지 5분 동안의 건수가 있다 | Grafana에서 "추적 id로 찾기"의 첫 조회로 오류를 본다. 같은 클래스의 오류는 5분 안에 다시 나면 따로 알리지 않고, 다른 클래스에서 나면 다시 온다 |
| 푸시 실패 | 푸시를 보내지 못했거나, 대기가 가득 차 알림 작업을 버렸다. 등록이 해제된 기기뿐인 실패는 알리지 않는다 | Grafana에서 `{env="prod", service="server"} \|~ "알림 발송 실패\|알림 작업 버림"`을 조회한다. `failures`에 FCM의 오류 코드와 건수가 있다 |
| 알림 규칙을 확인하지 못함 | Grafana가 Loki를 조회하지 못했다. 그동안 "서버의 오류"와 "푸시 실패"를 알리지 못한다 | "로그가 들어오지 않을 때"를 본다. 되살린 뒤 멈춘 동안의 `ERROR`를 "추적 id로 찾기"의 첫 조회로 본다. 5분 넘게 늦게 들어온 로그는 알리지 않는다 |
| 맥미니의 메모리가 모자람 | 맥미니의 메모리를 5분 동안 80% 넘게 썼다 | 화면 `서버`의 맥미니 칸에서 언제부터 늘었는지 본다. `docker stats --no-stream`으로 많이 쓰는 컨테이너를 본다 |
| 맥미니의 CPU가 모자람 | 맥미니의 CPU를 5분 동안 80% 넘게 썼다 | "맥미니의 메모리가 모자람"과 같다 |
| 운영 컨테이너의 메모리가 모자람 | 알림에 적힌 운영 컨테이너가 메모리를 5분 동안 상한의 80% 넘게 썼다. 상한이 없으면 Docker 가상 머신의 메모리와 비교한다 | 화면 `서버`의 컨테이너 칸에서 언제부터 늘었는지 본다 |
| 맥미니의 디스크가 모자람 | 맥미니의 디스크를 85% 넘게 썼다 | `df -h /System/Volumes/Data`와 `docker system df`로 쓴 곳을 본다. "하면 안 되는 것"의 명령으로 비우지 않는다 |
| 지표 스크립트가 멈춤 | `yak-metrics`가 5분 동안 지표 파일을 고치지 않았다. 그동안 맥미니와 컨테이너의 알림은 마지막 값만 본다 | "지표가 들어오지 않을 때"의 `launchctl print`와 기록을 본다 |
| 복용 알림의 확인이 멈춤 | 1분마다 도는 복용 알림의 확인이 5분 동안 성공하지 않았다. 그동안 예정 시각과 놓침의 알림이 가지 않는다 | "서버의 오류"가 함께 왔으면 그 오류를 본다. 오류가 없으면 작업이 돌지 않는 것이라 서버를 다시 만든다(`yak up -d --no-deps --force-recreate server`) |
| 처방의 종료가 멈춤 | 1시간마다 도는 기간이 지난 처방의 종료가 2시간 동안 성공하지 않았다 | "복용 알림의 확인이 멈춤"과 같다 |
| 오늘의 복용이 생기지 않음 | 0시 0분 10초에 도는 오늘의 복용 생성이 0시 5분까지 성공하지 않았다. 그날의 복용이 없다 | "서버의 오류"가 함께 왔으면 그 오류를 먼저 고친다. 0시 10분 뒤에 서버를 다시 만든다. 서버는 켜질 때 오늘의 복용을 만든다. 다시 만들면 켜질 때의 생성이 실패해도 해결의 알림이 온다. `yak logs --since 5m server \| grep DoseScheduler`에 `오늘의 복용 생성`이 나오는지 본다 |
| 백업이 멈춤 | 운영 DB의 백업이 2시간 동안 성공하지 않았거나, 성공한 시각의 지표가 없다 | "백업과 복구"의 "기록 보기"를 본다 |
| UptimeRobot의 Down | 밖에서 부른 `https://api.<도메인>/actuator/health`의 응답에 `"status":"UP"`이 없다 | 채널에 Grafana의 알림도 왔으면 그 알림의 할 일을 한다. 오지 않았으면 맥미니의 전기나 인터넷이 끊긴 것이다. 맥미니에 닿으면 `yak ps -a`와 `yak logs --tail 20 tunnel nginx`를 본다 |

### 웹훅 주소 바꾸기
주소를 아는 사람은 운영 장애 채널에 글을 쓴다. 유출되면 Discord에서 옛 웹훅을 먼저 지운다. 새 웹훅의 주소를 비밀번호 관리자에 넣고, "알림 켜기"의 2를 한 뒤 Grafana를 다시 만든다. UptimeRobot에 넣은 주소도 바꾼다.
```bash
yakmon up -d --no-deps --force-recreate grafana
```
확인: 1분 뒤에 "시험하기"의 첫 명령을 실행한다.

### UptimeRobot
담당자의 계정으로 한 번 한다. 맥미니 밖에서 5분마다 운영 서버를 부른다.

1. UptimeRobot에서 Keyword 모니터를 만든다. 주소는 `https://api.<도메인>/actuator/health`, 찾을 말은 `"status":"UP"`, 간격은 5분이고, 말이 없을 때 알리게 고른다. HTTP 모니터로 만들지 않는다. HTTP 모니터는 `HEAD`로 부르고 서버는 `GET`만 로그인 없이 받아 401이 된다. 무료 요금제에서는 방식을 바꾸지 못한다.
2. Integrations에서 Discord를 고르고 운영 장애 채널의 웹훅 주소를 넣는다. 장애와 해결을 모두 알리게 고르고, 만든 모니터에 붙인다. 무료 요금제에서 Discord를 고르지 못하면 이메일로 받는다.

확인: 모니터가 `Up`이다. 알림이 오는지는 운영의 터널을 멈춰 본다. 멈춘 동안 회원이 접속하지 못한다.
```bash
yak stop tunnel
```
기대 결과: 다음 확인(5분 간격) 뒤에 채널에 Down의 알림이 온다.
```bash
yak up -d
```
기대 결과: 다음 확인 뒤에 Up의 알림이 온다.

## IP 차단
맥미니의 launchd가 1분마다 `yak-block`으로 운영과 개발 서버의 접속 로그를 3분씩 보고, 아래 조건에 걸린 IP를 Cloudflare의 차단 목록 `blocked_ips`에 넣는다. 목록에 있는 IP의 요청은 운영과 개발 서버에서 모두 403을 받는다. 사람이 지울 때까지 풀리지 않는다.

| 조건 | 차단하지 않는 것 |
|---|---|
| 없는 경로를 1번 부름. 예: `/.env` | `/`, `/favicon.ico`, `/robots.txt`, `/apple-touch-icon…`, `/.well-known/…`, 개발 서버의 API 문서 |
| 10초에 100번을 넘게 부름 | |
| 429를 1분에 30번 받음 | |

통신사의 IP는 여러 사람이 함께 쓰는 경우가 있다. 차단하면 같은 IP의 다른 회원도 접속하지 못한다. IPv6는 앞의 64비트(`/64`)를 IP 하나로 본다.

### 차단 켜기
처음 한 번 한다. 메뉴의 이름이 다르면 설정의 이름으로 찾는다.

1. Cloudflare에서 차단 목록을 만든다. 계정의 Manage Account > Configurations > Lists > Create a list에서 이름은 `blocked_ips`, 종류는 IP다. 무료 요금제는 목록이 1개다. 다른 목록이 이미 있으면 멈추고 담당자에게 묻는다.
2. API 키를 만든다. My Profile > API Tokens > Create token > Start from scratch > Start with an Account policy에서 아래 값을 넣고, 키를 비밀번호 관리자에 넣는다. 키는 한 번만 보인다.

   | 항목 | 값 |
   |---|---|
   | 권한 | Account Filter Lists의 Edit. 다른 권한은 더하지 않는다 |
   | 대상 | Include, 이 계정 하나. 처음 값은 All accounts다 |
   | Token expiration, Client IP address filtering | No expiration으로 두고 IP는 비운다. IP를 제한하면 집의 IP가 바뀔 때 차단이 멈춘다 |
3. 키를 맥미니에 넣는다. "셸을 열 때마다"를 먼저 실행한다. 둘째 명령에 키를 붙여 넣고 Enter와 Ctrl-D를 누른다.
   ```bash
   mkdir -m 700 ~/yakmeogeotgae/block
   ```
   ```bash
   cat > ~/yakmeogeotgae/block/cloudflare_token
   ```
4. 계정 ID를 넣고 목록 ID를 찾는다. 계정 ID는 Cloudflare의 도메인 화면(Overview)의 API에 있다.
   ```bash
   account=<계정 ID>
   sed 's/.*/header = "Authorization: Bearer &"/' ~/yakmeogeotgae/block/cloudflare_token | curl -s -K - https://api.cloudflare.com/client/v4/accounts/$account/rules/lists | jq -r '.errors[], (.result[]? | "\(.id) \(.name) \(.kind)")'
   ```
   기대 결과: `<목록 ID> blocked_ips ip` 한 줄이 나온다. 그 ID를 적는다.
   ```bash
   printf 'ACCOUNT_ID=%s\nLIST_ID=%s\n' $account <목록 ID> > ~/yakmeogeotgae/block/env
   ```
5. 예외 IP를 적는다("예외 IP 적기"). 적을 IP가 없어도 파일은 만든다.
   ```bash
   touch ~/yakmeogeotgae/block/allow
   ```
   확인:
   ```bash
   stat -f '%Lp %z %N' ~/yakmeogeotgae/block ~/yakmeogeotgae/block/*
   ```
   기대 결과: 폴더는 700, 파일 셋은 600이다. `allow`를 뺀 파일의 크기(두 번째 값)가 0이 아니다.
6. Cloudflare의 Security rules > Create rule > Custom rules에서 규칙을 만든다. 이름은 `block-ip`, Action은 Block이다. Edit expression에 아래 식을 넣는다.
   ```
   ip.src in $blocked_ips
   ```
7. 스크립트와 launchd 설정을 설치한다. 스크립트가 바뀌었을 때도 이 명령으로 다시 설치한다. 배포는 스크립트를 바꾸지 않는다.
   ```bash
   mkdir -p ~/.local/bin ~/Library/LaunchAgents
   git -C ~/yakmeogeotgae/repo fetch -q origin develop
   git -C ~/yakmeogeotgae/repo show origin/develop:deploy/block/block.sh > ~/.local/bin/yak-block.new
   chmod 700 ~/.local/bin/yak-block.new
   mv ~/.local/bin/yak-block.new ~/.local/bin/yak-block
   git -C ~/yakmeogeotgae/repo show origin/develop:deploy/block/yakmeogeotgae-block.plist > ~/Library/LaunchAgents/yakmeogeotgae-block.plist
   ```
   확인:
   ```bash
   git -C ~/yakmeogeotgae/repo show origin/develop:deploy/block/block.sh | cmp - ~/.local/bin/yak-block && echo same
   plutil -lint ~/Library/LaunchAgents/yakmeogeotgae-block.plist
   ```
   기대 결과: `same`과 `OK`가 나온다.
8. launchd에 등록한다. launchd 설정이 바뀌었을 때는 먼저 "차단 멈추기"를 한다.
   ```bash
   launchctl bootstrap gui/$(id -u) ~/Library/LaunchAgents/yakmeogeotgae-block.plist
   ```
   확인 (2분 뒤):
   ```bash
   launchctl print gui/$(id -u)/yakmeogeotgae-block | grep -E 'runs =|last exit code'
   ```
   기대 결과: `runs`가 1 이상이고 `last exit code = 0`이다.

### 차단 멈추기
이미 차단한 IP는 풀리지 않는다. 다시 켜는 명령은 "차단 켜기"의 8이다.
```bash
launchctl bootout gui/$(id -u)/yakmeogeotgae-block
```
확인: "차단 켜기"의 8에 있는 `launchctl print`가 `Could not find service`를 낸다.

### 차단한 IP 보기
Cloudflare의 Manage Account > Configurations > Lists > `blocked_ips`에서 본다. 자동으로 차단한 IP의 메모에는 차단한 시각, 서버, 걸린 조건이 있다. 예: `2026-12-21 15:30:05 운영 없는 경로 /.env`. 시각은 마지막으로 목록에 넣은 시각이다. 접속 로그에 3분 동안 남은 IP를 매번 다시 넣어, 처음 차단한 시각과 3분까지 다르고 기록에도 여러 번 남는다. 목록에 넣는 IP는 10,000개까지다. 가득 차면 새 IP가 차단되지 않는다.

맥미니의 기록에는 차단한 수와 실패만 있다. 걸린 IP가 없는 확인은 기록하지 않는다.
```bash
tail -20 ~/Library/Logs/yakmeogeotgae-block.log
```

| 기록 | 할 일 |
|---|---|
| `차단했다` | 없다 |
| `접속 로그를 읽지 못했다` | `docker ps -a`에 그 컨테이너가 있는지 본다. 다른 서버의 차단은 계속된다 |
| `IPv6를 차단하지 않았다` | 맥미니의 IPv6 연결을 본다. IPv4의 차단은 계속된다 |
| `접속 로그에서 IP를 찾지 못했다` | 그 서버의 차단이 멈춰 있다. 바로 위의 `jq` 오류를 보고 스크립트를 고친다 |
| `예외 파일에 IP가 아닌 줄이 있다` | "예외 IP 적기"대로 고친다. 고칠 때까지 아무도 차단하지 않는다 |
| `예외 IP를 알아내지 못했다` | 맥미니의 인터넷과 `allow` 파일이 있는지 본다. 그동안 아무도 차단하지 않는다 |
| `Cloudflare에 요청하지 못했다` | 맥미니의 인터넷과 Cloudflare의 상태를 본다. 1분 뒤의 실행이 다시 넣는다 |
| `Cloudflare의 오류` | `9106`이나 `10000`은 키가 틀린 것이다. "API 키 바꾸기"를 한다. 다른 번호는 Cloudflare의 문서에서 찾는다 |
| `차단했는지 확인하지 못했다` | 목록이 가득 찼는지 본다. 1분 뒤의 실행이 다시 넣는다 |

### 요청이 많은 IP 찾기
Grafana의 Explore에서 본다("노트북에서 접속하기"). 요청이 많은 IP는 아래의 조회를 적은 뒤 Options의 Type을 Instant로 바꾸고 실행한다. 최근 1시간의 요청 수가 나온다.
```
topk(10, sum by (ip) (count_over_time({env="prod", service="nginx"} | json | ip!="" [1h])))
```
그 IP가 부른 경로는 아래로 본다.
```
{env="prod", service="nginx"} | json | ip="<IP>"
```
Cloudflare가 거절한 요청은 nginx에 오지 않는다. 그 요청은 Cloudflare의 Security > Analytics에서 본다.

### 손으로 차단하기
`blocked_ips`에서 Add items를 누르고 IP와 이유를 적는다. IPv6는 `2001:db8:1:2::/64`처럼 앞의 네 칸과 `::/64`로 적는다.

확인: 1분 뒤 nginx의 접속 로그에 그 IP의 새 요청이 없다.
```bash
yak logs --no-log-prefix --since 1m nginx | grep -cF '"ip":"<IP>"'
```
기대 결과: `0`이 나온다.

### 풀기
1. 다시 걸리면 안 되는 IP면 먼저 예외에 적는다("예외 IP 적기").
2. 메모의 시각에서 5분이 지난 뒤에 `blocked_ips`에서 그 IP를 지운다. 먼저 지우면 접속 로그에 남은 요청으로 다시 차단된다.

확인: 1분 뒤 그 IP에서 `https://api.<도메인>/actuator/health`를 부르면 200이 온다.

### 예외 IP 적기
맥미니와 같은 인터넷을 쓰는 기기는 적지 않아도 차단하지 않는다. 맥미니의 공인 IP가 바뀌어도 같다. 다른 곳에서 개발하는 사람의 IP를 `~/yakmeogeotgae/block/allow`에 한 줄에 하나씩 적는다. `#` 뒤는 설명이다.
```
203.0.113.9        # 사무실
2001:db8:1:2::/64  # 사무실의 IPv6
```
IPv4는 `/24` 같은 범위를 적지 못한다. IP는 그곳에서 `curl -4 -s https://1.1.1.1/cdn-cgi/trace | grep '^ip='`로 본다. IPv6는 `curl -6 -s 'https://[2606:4700:4700::1111]/cdn-cgi/trace' | grep '^ip='`로 보고, 나오지 않으면 적지 않는다.

확인:
```bash
sed -e 's/#.*//' -e 's/[[:space:]]//g' -e '/^$/d' ~/yakmeogeotgae/block/allow
```
기대 결과: 적은 IP만 한 줄에 하나씩 나온다. 다음 실행부터 쓴다. 이미 차단된 IP는 "풀기"를 따로 한다.

### API 키 바꾸기
1. Cloudflare의 My Profile > API Tokens에서 그 키의 Roll을 누른다. 옛 키는 바로 멈춘다. 새 키를 비밀번호 관리자에 넣는다.
2. 새 키를 붙여 넣고 Enter와 Ctrl-D를 누른다.
   ```bash
   cat > ~/yakmeogeotgae/block/cloudflare_token
   ```
3. 확인:
   ```bash
   . ~/yakmeogeotgae/block/env
   sed 's/.*/header = "Authorization: Bearer &"/' ~/yakmeogeotgae/block/cloudflare_token | curl -s -K - https://api.cloudflare.com/client/v4/accounts/$ACCOUNT_ID/rules/lists | jq -r '.errors[], (.result[]? | "\(.id) \(.name) \(.kind)")'
   ```
   기대 결과: `<목록 ID> blocked_ips ip` 한 줄이 나온다.
4. 유출된 경우에는 `blocked_ips`에 모르는 IP가 있거나 비어 있는지 본다.

## 백업과 복구
맥미니의 launchd가 매시 5분에 `yak-backup`으로 운영 DB를 통째로 읽어 `age`의 공개 키로 암호화하고, Cloudflare R2의 버킷 `yakmeogeotgae-backup`에 `<연-월-일>T<시분>.dump.age`로 올린다. 이름의 시각은 한국 시간이다. R2는 올린 지 7일이 안 된 백업의 삭제와 덮어쓰기를 거절하고, 30일이 지난 백업을 지운다. 개발 서버의 DB, 로그, 지표는 백업하지 않는다.

- 푸는 키는 노트북의 비밀번호 관리자에만 둔다. 맥미니에 절대 두지 않는다. 푸는 키를 잃으면 백업을 열지 못한다.
- 백업이 2시간 동안 성공하지 않으면 "백업이 멈춤"의 알림이 온다("장애 알림"). 실패한 이유는 "기록 보기"로 본다.
- 되살리면 길게는 마지막 백업 뒤 1시간의 기록이 없어진다. 백업 뒤에 로그인한 회원은 다시 로그인하고, 백업 뒤에 탈퇴한 회원과 삭제한 가족이 다시 생긴다.

### 백업 켜기
처음 한 번 한다. 메뉴의 이름이 다르면 설정의 이름으로 찾는다.

1. Cloudflare의 Storage & databases > R2 Object Storage에서 Activate R2를 누른다. 결제 수단을 요구하는 경우가 있다. 무료는 한 달에 10GB까지다.
2. Create bucket에서 버킷을 만든다.

   | 항목 | 값 |
   |---|---|
   | Bucket name | `yakmeogeotgae-backup` |
   | Location | Automatic의 Provide a location hint에서 Asia-Pacific (APAC). Specify jurisdiction은 고르지 않는다 |
   | Default Storage Class | Standard. 무료 10GB는 Standard에만 있다 |
3. 버킷의 Settings에서 아래 표를 설정한다.

   | 카드 | 값 |
   |---|---|
   | Bucket Lock Rules > Add | Rule Name은 `lock-7-days`, All objects in this bucket, Retention period는 Days와 7. 처음 값은 Indefinite(무기한)다 |
   | Object Lifecycle Rules > Add | Rule name은 `delete-30-days`, prefix는 비우고, Delete uploaded objects after는 30과 Days. 처음부터 있는 `Default Multipart Abort Rule`은 그대로 둔다 |
   | Public Development URL, Custom Domains | 켜지 않고 더하지 않는다 |

   확인: `lock-7-days`가 `All objects`와 `7 day(s)`, `delete-30-days`가 `Delete objects after 30 day(s)`이고 둘 다 `Enabled`다. Public Development URL이 `disabled`이고 Custom Domains에 도메인이 없다.
4. API 키를 만든다. R2 Object Storage의 Account Details > Manage API Tokens > Create Account API token에서 아래 값을 넣는다. Access Key ID와 Secret Access Key를 비밀번호 관리자에 넣는다. 한 번만 보인다. 함께 나오는 Token value는 쓰지 않는다.

   | 항목 | 값 |
   |---|---|
   | Permissions | Object Read & Write. 처음 값은 Object Read only다 |
   | Specify bucket(s) | Apply to specific buckets only와 `yakmeogeotgae-backup`. 처음 값은 모든 버킷이다 |
   | TTL, Client IP Address Filtering | Forever로 두고 IP는 비운다. IP를 제한하면 집의 IP가 바뀔 때 백업이 멈춘다 |
5. 노트북에서 암호화 키를 만든다. 푸는 키는 화면과 파일에 남지 않게 클립보드로 받고, 공개 키는 파일로 받는다.
   ```bash
   brew install age
   age-keygen | grep '^AGE-SECRET-KEY-' | pbcopy
   pbpaste | age-keygen -y > ~/yakmeogeotgae-backup.pub
   cut -c 1-4 ~/yakmeogeotgae-backup.pub
   ```
   기대 결과: 마지막 줄이 `age1`이다. 클립보드의 한 줄이 푸는 키다. 바로 비밀번호 관리자에 붙여 넣고 클립보드를 비운다.
   ```bash
   pbcopy < /dev/null
   ```
6. 맥미니에 `age`를 설치한다. Homebrew를 설치한 계정으로 실행한다.
   ```bash
   brew install age
   ```
   서버 전용 사용자로 폴더를 만든다. "셸을 열 때마다"를 먼저 실행한다.
   ```bash
   mkdir -p -m 700 ~/yakmeogeotgae/backup
   ```
   노트북에서 공개 키를 보낸다. 노트북에 파일이 없으면 먼저 `pbpaste | age-keygen -y > ~/yakmeogeotgae-backup.pub`을 터미널에 붙여 넣고, 비밀번호 관리자에서 푸는 키를 복사한 뒤 Enter를 누른다.
   ```bash
   ssh <맥미니> 'umask 077; sed "s/^/PUBLIC_KEY=/" > ~/yakmeogeotgae/backup/env' < ~/yakmeogeotgae-backup.pub
   ```
   맥미니에서 계정 ID를 적는다. R2 Object Storage의 Account Details에 있다.
   ```bash
   printf 'ACCOUNT_ID=%s\nBUCKET=yakmeogeotgae-backup\n' <계정 ID> >> ~/yakmeogeotgae/backup/env
   ```
   아래 명령을 실행하고 `<Access Key ID>:<Secret Access Key>`를 한 줄로 적은 뒤 Enter와 Ctrl-D를 누른다.
   ```bash
   cat > ~/yakmeogeotgae/backup/r2_key
   ```
   확인:
   ```bash
   /opt/homebrew/bin/age --version
   stat -f '%Lp %N' ~/yakmeogeotgae/backup ~/yakmeogeotgae/backup/*
   grep -cE '^(PUBLIC_KEY=age1|ACCOUNT_ID=[0-9a-f]{32}$|BUCKET=yakmeogeotgae-backup$)' ~/yakmeogeotgae/backup/env
   grep -cE '^[0-9a-f]{32}:[0-9a-f]{64}$' ~/yakmeogeotgae/backup/r2_key
   ```
   기대 결과: `age`의 버전이 나온다. 폴더는 700, 파일은 600이다. 마지막 두 줄은 `3`과 `1`이다.
7. 스크립트와 launchd 설정을 설치한다. 스크립트가 바뀌었을 때도 이 명령으로 다시 설치한다. 배포는 스크립트를 바꾸지 않는다.
   ```bash
   mkdir -p ~/.local/bin ~/Library/LaunchAgents
   git -C ~/yakmeogeotgae/repo fetch -q origin develop
   git -C ~/yakmeogeotgae/repo show origin/develop:deploy/backup/backup.sh > ~/.local/bin/yak-backup.new
   chmod 700 ~/.local/bin/yak-backup.new
   mv ~/.local/bin/yak-backup.new ~/.local/bin/yak-backup
   git -C ~/yakmeogeotgae/repo show origin/develop:deploy/backup/yakmeogeotgae-backup.plist > ~/Library/LaunchAgents/yakmeogeotgae-backup.plist
   ```
   확인:
   ```bash
   git -C ~/yakmeogeotgae/repo show origin/develop:deploy/backup/backup.sh | cmp - ~/.local/bin/yak-backup && echo same
   plutil -lint ~/Library/LaunchAgents/yakmeogeotgae-backup.plist
   ```
   기대 결과: `same`과 `OK`가 나온다.
8. 손으로 한 번 백업한다. 매시 5분에는 하지 않는다. 같은 분의 백업은 이름이 같아 R2가 거절한다.
   ```bash
   yak-backup
   ```
   기대 결과: `백업했다: <이름> <크기>바이트`가 나오고, Cloudflare의 버킷에 그 이름의 파일이 있다. `~/yakmeogeotgae/metrics/backup.prom`에 성공한 시각이 적힌다. `백업하지 못했다`가 나오면 "기록 보기"의 표를 본다.
9. 올린 백업을 맥미니의 키로 지우지 못하는지 본다. 잠금이 없으면 이 명령이 그 백업을 지운다. 8에서 만든 백업으로만 한다.
   ```bash
   . ~/yakmeogeotgae/backup/env
   sed 's/.*/user = "&"/' ~/yakmeogeotgae/backup/r2_key | curl -s -o /dev/null -w '%{http_code}\n' -K - --aws-sigv4 aws:amz:auto:s3 -X DELETE "https://$ACCOUNT_ID.r2.cloudflarestorage.com/$BUCKET/<이름>"
   ```
   기대 결과: `409`가 나오고 버킷에 그 파일이 그대로 있다. `204`가 나오면 잠금이 없는 것이다. 3을 다시 한다.
10. 노트북에서 그 백업이 푸는 키로 열리는지 본다. Cloudflare의 버킷에서 그 파일의 `...` > Download로 받는다. 아래 명령을 터미널에 먼저 붙여 넣고, 비밀번호 관리자에서 푸는 키를 복사한 뒤 Enter를 누른다.
    ```bash
    pbpaste | age -d -i - <받은 파일> | head -c 5
    pbcopy < /dev/null
    ```
    기대 결과: `PGDMP`가 나온다. `no identity matched`가 나오면 맥미니의 공개 키가 이 푸는 키의 것이 아니다. 5와 6을 다시 한다. `unknown identity type`이나 `no identities found`가 나오면 클립보드에 푸는 키가 없는 것이다.
11. launchd에 등록한다. launchd 설정이 바뀌었을 때는 먼저 "백업 멈추기"를 한다.
    ```bash
    launchctl bootstrap gui/$(id -u) ~/Library/LaunchAgents/yakmeogeotgae-backup.plist
    ```
    확인 (다음 매시 10분 뒤):
    ```bash
    launchctl print gui/$(id -u)/yakmeogeotgae-backup | grep -E 'runs =|last exit code'
    tail -1 ~/Library/Logs/yakmeogeotgae-backup.log
    ```
    기대 결과: `runs`가 1 이상이고 `last exit code = 0`이다. 마지막 줄이 그 시각의 `백업했다`다.

### 백업 멈추기
멈춘 동안의 백업은 없다. 다시 켜는 명령은 "백업 켜기"의 11이다.
```bash
launchctl bootout gui/$(id -u)/yakmeogeotgae-backup
```
확인: "백업 켜기"의 11에 있는 `launchctl print`가 `Could not find service`를 낸다.

### 기록 보기
```bash
tail -20 ~/Library/Logs/yakmeogeotgae-backup.log
```
기대 결과: 시각마다 `백업했다`가 한 줄 있다. 마지막 `백업했다`가 1시간보다 앞이면 그 뒤의 백업이 없는 것이다. 실패한 백업은 다시 하지 않고 다음 매시 5분의 백업을 기다린다. 실패의 바로 윗줄에 도구의 오류가 있다. R2가 거절한 실패에는 없고 HTTP의 값만 있다.

| 기록 | 할 일 |
|---|---|
| `백업했다` | 없다 |
| `DB를 읽거나 암호화하지 못했다` | 종료 값의 뒤가 0이 아니면 디스크에 빈 곳이 있는지 보고, "백업 켜기"의 6에 있는 확인을 한다. 앞만 0이 아니면 `yak ps -a`로 DB가 떠 있는지 본다 |
| `R2에 올리지 못했다` | HTTP가 `000`이면 맥미니의 인터넷, Cloudflare의 상태, `env`의 `ACCOUNT_ID`를 본다. `400`, `401`, `403`이면 "백업 켜기"의 6에 있는 확인을 하고, Cloudflare에 그 키가 있는지 본다. 모두 맞는데 `400`이면 올리는 도중에 파일이 깨진 것이라 다음 시각의 백업을 본다. `409`면 같은 분에 올린 백업이 이미 있다 |
| `다른 백업이 돌고 있다` | 손으로 한 백업과 겹친 것이다. 다음 시각에도 나오면 `pgrep -fl yak-backup`으로 멈춘 백업을 찾는다 |
| `env 파일을 읽지 못했다`, `r2_key 파일을 읽지 못했다`, `폴더가 없다` | "백업 켜기"의 6을 한다 |
| `암호화한 파일의 해시를 구하지 못했다` | 바로 윗줄의 오류를 본다 |
| `성공한 시각을 적지 못했다` | 백업은 성공했다. `~/yakmeogeotgae/metrics` 폴더가 있는지 본다("지표 스크립트 설치하기"). 그대로 두면 2시간 뒤에 "백업이 멈춤"의 알림이 온다 |

지난 시각의 기록이 없으면 launchd의 상태를 본다.
```bash
launchctl print gui/$(id -u)/yakmeogeotgae-backup | grep -m 1 'state ='
```

| 결과 | 할 일 |
|---|---|
| `state = running` | 앞의 백업이 끝나지 않은 것이다. Docker가 응답하지 않으면 끝나지 않고, launchd는 그동안 새 백업을 시작하지 않는다. `docker ps`가 응답하는지 본 뒤 `launchctl kickstart -k gui/$(id -u)/yakmeogeotgae-backup`으로 끊고 다시 백업한다 |
| `state = not running` | 그 시각에 맥미니가 꺼져 있었는지 본다 |
| `Could not find service` | 등록되지 않은 것이다. "백업 켜기"의 11을 한다 |

### 되살리기
맥미니와 DB 컨테이너가 살아 있는 경우의 순서다. 맥미니를 새로 마련한 경우에는 "새 맥미니에서 되살리기"를 한다. 서버를 멈춘 동안 요청이 실패한다. "모든 값에 같은 것"의 시각을 피한다.

1. 맥미니에서 백업을 멈추고, 서버를 멈추고, 지금 상태를 백업한다. 백업을 멈추지 않으면 되살리는 도중의 DB가 백업으로 올라간다.
   ```bash
   launchctl bootout gui/$(id -u)/yakmeogeotgae-backup
   yak stop server
   yak-backup
   ```
   기대 결과: `백업했다: <이름>`이 나온다. `백업하지 못했다`가 나오면 `yak ps -a`로 `db`를 본다. `Up`이면 그대로 2로 간다. 멈춰 있으면 `yak up -d db`로 켜고 `yak-backup`을 다시 한다. 계속 `Restarting`이면 "DB가 뜨지 않을 때 되살리기"를 한다.
2. 노트북에서 되살릴 백업을 받는다. Cloudflare의 버킷에서 그 파일의 `...` > Download다.

   | 경우 | 고를 백업 |
   |---|---|
   | 데이터가 망가짐 | 망가지기 전의 마지막 백업 |
   | 맥미니의 계정이 뚫림 | 버킷에 올라온 시각(Modified)이 뚫리기 전인 마지막 백업. 맥미니의 R2 키를 가진 사람은 앞선 시각의 이름으로도 백업을 올린다 |
   | 그 밖 | 1의 백업 |
3. 맥미니에서 지금의 DB를 `yakmeogeotgae_old`로 바꿔 남긴다.
   ```bash
   yak exec -T db psql -U postgres -v ON_ERROR_STOP=1 -c 'ALTER DATABASE yakmeogeotgae RENAME TO yakmeogeotgae_old' < /dev/null
   ```
   기대 결과: `ALTER DATABASE`가 나온다. `already exists`가 나오면 지난 복구의 DB가 남은 것이다. 8을 먼저 한다. `is being accessed by other users`가 나오면 서버가 멈췄는지 본다.
4. 노트북에서 백업을 풀어 맥미니의 DB로 보낸다. 아래 명령을 터미널에 먼저 붙여 넣고, 비밀번호 관리자에서 푸는 키를 복사한 뒤 Enter를 누른다. 푼 백업은 디스크에 쓰지 않는다.
   ```bash
   pbpaste | age -d -i - <받은 파일> | ssh <맥미니> 'zsh -lc "docker exec -i yakmeogeotgae-db-1 pg_restore -U postgres --create --exit-on-error -d postgres"'; echo $pipestatus
   pbcopy < /dev/null
   ```
   기대 결과: 오류 없이 `0 0 0`이 나온다. DB와 테이블의 주인, 계정의 권한이 함께 돌아온다.

   0이 아닌 값이 있으면 실패한 것이다. 맥미니에서 DB의 목록을 본다.
   ```bash
   yak exec -T db psql -U postgres -Atc "select datname from pg_database where datname like 'yakmeogeotgae%'" < /dev/null
   ```
   기대 결과: `yakmeogeotgae_old`가 있다. 없으면 멈춘다. 아래 명령이 하나 남은 운영 DB를 지운다. 있으면 만들다 만 DB를 지우고 이름을 되돌린 뒤, 원인을 고치고 3부터 다시 한다.
   ```bash
   yak exec -T db psql -U postgres -v ON_ERROR_STOP=1 -c 'DROP DATABASE IF EXISTS yakmeogeotgae' -c 'ALTER DATABASE yakmeogeotgae_old RENAME TO yakmeogeotgae' < /dev/null
   ```
5. 맥미니에서 회원 id의 다음 값을 1,000 올린다. 올리지 않으면 새 회원이 백업 뒤에 가입한 회원의 id를 받고, 그 회원의 액세스 토큰(1시간)으로 새 회원의 정보가 보인다. 되살린 백업의 시각 뒤에 가입한 회원이 1,000명을 넘으면 그 수보다 크게 올린다.
   ```bash
   yak exec -T db psql -U postgres -d yakmeogeotgae -Atc "select setval('member_id_seq', (select last_value from member_id_seq) + 1000)" < /dev/null
   ```
   기대 결과: 수 하나가 나온다.
6. 테이블마다 행의 수를 본다.
   ```bash
   for db in yakmeogeotgae yakmeogeotgae_old; do
     echo "== $db"
     yak exec -T db psql -U postgres -d $db -Atc "select table_name || ' ' || (xpath('/row/n/text()', query_to_xml('select count(*) as n from public.' || quote_ident(table_name), false, true, '')))[1] from information_schema.tables where table_schema = 'public' and table_type = 'BASE TABLE' order by 1" < /dev/null
   done
   ```
   기대 결과: 1의 백업으로 되살렸으면 두 DB의 수가 모두 같다. 더 앞의 백업이면 `yakmeogeotgae`의 수는 그 백업의 시각의 것이다. 테이블의 수가 같거나 적고, `member`가 0이 아니다.

   백업보다 새 마이그레이션은 서버가 켜지며 적용한다. 데이터를 망가뜨린 것이 서버의 버전이면 같은 일이 되풀이되므로, 켜기 전에 원인을 고친 버전이나 망가지기 전의 버전으로 바꾼다.
   ```bash
   sha=<커밋 SHA>
   docker image inspect yakmeogeotgae-server:$sha --format ok
   (umask 022 && git -C ~/yakmeogeotgae/repo fetch -q origin && git -C ~/yakmeogeotgae/repo checkout -q --detach $sha)
   sed -i '' "s|^SERVER_IMAGE=.*|SERVER_IMAGE=yakmeogeotgae-server:$sha|" ~/yakmeogeotgae/env
   ```
   기대 결과: `ok`가 나온다. 나오지 않으면 "4. 서버 이미지"로 그 커밋의 이미지를 보낸다. 나중에 폴더를 최신으로 바꿀 때는 `git -C ~/yakmeogeotgae/repo switch develop`을 먼저 한다.

   서버를 켠다.
   ```bash
   yak up -d
   curl -s http://127.0.0.1:8080/actuator/health
   ```
   기대 결과: `{"status":"UP"}`이 나온다. 서버가 시작하는 동안에는 nginx가 502를 낸다.
7. 백업을 다시 켠다("백업 켜기"의 11). "되살아난 탈퇴 회원 찾기"를 한다.
8. 담당자가 되살린 DB에 이상이 없다고 본 뒤에 옛 DB를 지운다. 되돌리지 못한다. 백업 뒤에 탈퇴한 회원의 정보가 옛 DB에도 있다. 노트북에 받은 파일도 지운다.
   ```bash
   yak exec -T db psql -U postgres -c 'DROP DATABASE yakmeogeotgae_old' < /dev/null
   ```
   기대 결과: `DROP DATABASE`가 나온다.

### DB가 뜨지 않을 때 되살리기
맥미니는 살아 있고 DB의 파일이 깨져 `db`가 계속 다시 시작하는 경우의 순서다. "되살리기"의 1로 백업과 서버를 먼저 멈춘다.

1. 원인을 본다.
   ```bash
   yak logs --tail 20 db
   df -h ~
   ```
   디스크에 빈 곳이 없거나 설정을 바꾼 뒤부터 뜨지 않으면 파일이 깨진 것이 아니다. 그 원인을 고치고 `yak up -d db`로 켠다. 2부터는 하지 않는다.
2. 깨진 DB의 볼륨을 다른 볼륨에 복사해 남긴다.
   ```bash
   yak rm -sf server db
   docker volume create yakmeogeotgae_db-data-old
   docker run --rm -v yakmeogeotgae_db-data:/from:ro -v yakmeogeotgae_db-data-old:/to $(yak config --images db) sh -c 'cp -a /from/. /to/ && du -s /from /to'
   ```
   기대 결과: 마지막 두 줄의 수가 같다. 다르거나 오류가 나오면 멈춘다. 같으면 깨진 볼륨을 지운다.
   ```bash
   docker volume rm yakmeogeotgae_db-data
   ```
3. "새 맥미니에서 되살리기"의 2부터 4까지 한다. 빈 볼륨이 새로 생긴다.
4. "되살리기"의 7을 한다.
5. 담당자가 되살린 DB에 이상이 없다고 본 뒤에 복사한 볼륨과 노트북에 받은 파일을 지운다. 되돌리지 못한다.
   ```bash
   docker volume rm yakmeogeotgae_db-data-old
   ```

### 새 맥미니에서 되살리기
맥미니의 디스크가 고장 나 DB가 없는 경우의 순서다. 로그도 없어 되살아난 탈퇴 회원을 찾지 못한다.

1. "처음 구축"의 1부터 4까지 한다. 2의 비밀 값은 새로 만들지 않고 비밀번호 관리자의 것을 넣는다. `jwt_secret`을 새로 만들면 모든 회원이 로그아웃된다.
2. DB만 띄운다.
   ```bash
   yak up -d db
   yak ps -a --format '{{.Service}} {{.Status}}'
   ```
   기대 결과: `db`가 `Up … (healthy)`다.
3. "되살리기"의 2부터 6까지 한다. 2에서 1의 백업은 없으니 마지막 백업을 고른다. 6의 `yakmeogeotgae_old`는 빈 DB라 수가 나오지 않는다.
4. "되살리기"의 8로 빈 `yakmeogeotgae_old`를 지운다.
5. "처음 구축"의 7로 접속을 확인한다.
6. "백업 켜기"의 6부터 한다. R2 키는 비밀번호 관리자의 것을 넣는다.
7. 개발 서버, 수집기, IP 차단을 각 절의 순서로 다시 만든다.

### 되살아난 탈퇴 회원 찾기
백업의 시각 뒤에 탈퇴한 회원은 되살린 DB에 다시 있다. Grafana의 Explore에서 기간을 백업 이름의 시각부터 서버를 멈춘 시각까지로 고르고 아래를 조회한다("노트북에서 접속하기").
```
{env="prod", service="server"} |= "[MemberService] 탈퇴"
```
기대 결과: 그동안 탈퇴한 회원마다 `memberId=<id>`가 있는 로그가 한 건 나온다. 없으면 되살아난 회원이 없다. 찾은 회원의 처리는 담당자가 정한다. 삭제한 가족은 찾지 않는다. 가족장이 다시 지울 때까지 남는다.

### R2 키 바꾸기
1. 유출된 경우에는 R2 Object Storage의 Account Details > Manage API Tokens에서 옛 키를 먼저 지운다(`...` > Delete). 새 키를 넣을 때까지 백업이 실패한다.
2. "백업 켜기"의 4로 새 키를 만들고 비밀번호 관리자에 넣는다.
3. 맥미니에서 "백업 켜기"의 6에 있는 `cat > ~/yakmeogeotgae/backup/r2_key`로 새 키를 넣는다.
4. "백업 켜기"의 8로 확인한다. 맥미니의 계정이 뚫린 경우에는 3과 4 대신 "백업 켜기"의 6부터 10까지 한다. 뚫은 사람이 `env`의 공개 키를 바꿔 두었으면, `백업했다`가 나와도 그 백업은 푸는 키로 열리지 않는다.
5. 옛 키를 지운다. 유출된 경우에는 버킷에 모르는 파일이 있거나 7일보다 오래된 백업이 사라졌는지 본다.

### 암호화 키 바꾸기
옛 키로 잠근 백업은 R2에 30일 동안 남는다. 다시 잠그지 못하고, 7일 동안은 지우지도 못한다.

1. "백업 켜기"의 5로 새 키를 만든다. 비밀번호 관리자에는 새 항목으로 넣고, 옛 푸는 키는 지우지 않는다.
2. "백업 켜기"의 6에서 공개 키를 보내는 명령과 계정 ID를 적는 명령으로 `env`를 다시 만든다.
3. "백업 켜기"의 8과 10으로 새 백업이 새 푸는 키로 열리는지 본다.
4. 30일 뒤에 비밀번호 관리자에서 옛 푸는 키를 지운다. 그 전에 지우면 옛 백업을 열지 못한다.
5. 푸는 키가 유출된 경우에는 "R2 키 바꾸기"도 한다. 옛 백업은 R2 키나 Cloudflare 계정도 가진 사람이 연다.
