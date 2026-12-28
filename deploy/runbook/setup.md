# 처음 구축

운영 환경을 새 맥미니에 처음 만드는 순서다. 1부터 8까지 차례로 한다.

## 1. 폴더와 저장소
```bash
mkdir -m 700 ~/yakmeogeotgae ~/yakmeogeotgae/secrets
git clone https://github.com/yakmeogeotgae/backend.git ~/yakmeogeotgae/repo
git -C ~/yakmeogeotgae/repo tag --merged origin/main --sort=-version:refname | head -1
```
마지막 줄이 운영에 내보낸 마지막 버전이다. 아래의 `<버전>`에 모두 이 값을 적는다. 폴더를 그 버전으로 맞춘다.
```bash
git -C ~/yakmeogeotgae/repo checkout -q --detach <버전>
```
확인:
```bash
git -C ~/yakmeogeotgae/repo describe --tags
```
기대 결과: `<버전>`이 나온다.

## 2. 비밀 값 파일
[README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다. DB 비밀번호 셋과 `jwt_secret`은 새로 만든다.
```bash
cd ~/yakmeogeotgae/secrets
for name in postgres_password db_app_password db_migration_password; do openssl rand -hex 32 > $name; done
openssl rand -base64 48 > jwt_secret
```

`apple_private_key`는 아래 명령을 실행하고, 내용을 붙여 넣은 뒤 Enter와 Ctrl-D를 누른다. 값이 셸의 기록에 남지 않는다.
```bash
cat > apple_private_key
```

`kakao_admin_key`는 [secrets.md](secrets.md)의 "kakao_admin_key" 1과 2로, `firebase_credentials`는 [secrets.md](secrets.md)의 "firebase_credentials" 1부터 3까지로 넣는다.

준비되지 않은 키는 서버가 뜨는 가짜 값을 넣는다. 가짜 값으로는 카카오 연결 해제, Apple 토큰 해지, 푸시가 되지 않는다. 키가 준비되면 [secrets.md](secrets.md)의 순서로 넣는다.
```bash
echo placeholder > kakao_admin_key
```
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
기대 결과: 폴더는 700, 파일 여덟은 600이고 주인은 서버 전용 사용자다. 크기(세 번째 값)가 0인 파일이 없다.

## 3. 환경 변수 파일
준비되지 않은 ID는 `KAKAO_APP_ID`에 `1`, `APPLE_*`에 `placeholder`를 적는다. 가짜 ID로는 그 로그인이 되지 않는다.
```bash
cat > ~/yakmeogeotgae/env <<END
SERVER_IMAGE=ghcr.io/yakmeogeotgae/server:<버전>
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

## 4. 서버 이미지
GitHub Actions가 만들어 개발 서버에서 확인한 이미지를 받는다.
```bash
docker pull -q ghcr.io/yakmeogeotgae/server:<버전>
```
확인:
```bash
docker image inspect $(sed -n 's/^SERVER_IMAGE=//p' ~/yakmeogeotgae/env) --format '{{.Architecture}}'
```
기대 결과: `arm64`가 나온다. `No such image`가 나오면 `SERVER_IMAGE`의 버전이 받은 것과 다르다.

## 5. Compose 띄우기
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

## 6. Cloudflare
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
기대 결과: 네 컨테이너가 모두 `Up`이고, 연결의 기록이 나온다. 설정은 7단계에서 확인한다. IP 차단은 7단계를 마친 뒤에 켠다([block.md](block.md)의 "차단 켜기").

## 7. 접속 확인
노트북에서 실행한다. IP 차단을 켠 뒤에는 예외 IP에서만 실행한다([block.md](block.md)의 "예외 IP 적기"). 다른 IP에서 실행하면 그 IP가 차단된다. 앞의 확인이 뒤의 횟수에 들어가지 않게, 429를 받은 뒤에는 1분을 기다린다.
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

로그인과 가입의 횟수 제한:
```bash
for api_path in auth/login members; do
  for i in {1..6}; do curl -s -o /dev/null -w '%{http_code}\n' -X POST -H 'Content-Type: application/json' -d '{}' https://$api/api/v1/$api_path; done
  curl -s -w '\n' -X POST -H 'Content-Type: application/json' -d '{}' https://$api/api/v1/$api_path
done
```
기대 결과: 400이 다섯 번, 429가 한 번 나오고, 이어지는 응답의 코드는 `DEFAULT_TOO_MANY_REQUESTS`다. 이것이 로그인과 가입에서 한 번씩, 두 번 나온다.

Cloudflare의 횟수 제한:
```bash
seq 300 | xargs -P 20 -I{} curl -s -o /dev/null -w '%{http_code}\n' https://$api/actuator/health | sort | uniq -c
sleep 15
curl -s -o /dev/null -w '%{http_code}\n' https://$api/actuator/health
```
기대 결과: 200과 429가 섞여 나오고, 15초 뒤에는 200이 나온다. Cloudflare가 횟수를 늦게 집계해, 100번을 넘긴 뒤에도 한동안 200이 나온다. 300번이 10초 안에 끝나지 않으면 `-P`의 수를 늘린다.

## 8. 재시동 확인
다른 서비스도 함께 멈춘다. 담당자가 정한 시각에 한다. 0시 앞뒤는 피한다([secrets.md](secrets.md)의 "모든 값에 같은 것"). 아래 명령은 맥미니의 관리자 계정으로 실행한다.
```bash
sudo shutdown -r now
```
맥미니에 로그인하거나 명령을 실행하지 않고 5분을 기다린 뒤, 노트북에서 확인한다.
```bash
curl -si https://api.<도메인>/actuator/health
```
기대 결과: 200과 `{"status":"UP"}`이 나온다. 맥미니의 `yak ps`에 네 컨테이너가 `Up`이다. 확인한 뒤 DB 백업을 켜고([backup.md](backup.md)의 "백업 켜기"), 자동 배포를 켠다([prod-deploy.md](prod-deploy.md)의 "자동 배포 켜기").
