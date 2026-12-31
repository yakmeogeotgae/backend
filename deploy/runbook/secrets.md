# 운영의 비밀 값 바꾸기

개발 서버의 비밀 값은 [dev-server.md](dev-server.md)의 "비밀 값 바꾸기"로 바꾼다.

## 유출된 때
깃에 올라간 값은 커밋을 지워도 유출된 것으로 본다. 유출된 값에 맞는 줄을 먼저 하고, 아래의 순서로 값을 바꾼다. 맥미니의 계정이 뚫렸으면 운영과 개발 서버의 비밀 값을 모두 바꾸고(운영은 열넷, 개발 서버는 여덟), IP 차단의 API 키와 백업의 R2 키도 바꾼다.

| 유출된 값 | 먼저 할 일 |
|---|---|
| `tunnel_token` | Cloudflare에서 토큰을 바꾸고 옛 연결을 끊는다("tunnel_token"의 1). 바꿀 때까지 접속이 끊긴다 |
| `firebase_credentials` | Google Cloud에서 옛 키를 지운다. 바꿀 때까지 푸시가 가지 않는다 |
| `apple_private_key` | Apple 개발자 화면에서 옛 키를 지운다. 바꿀 때까지 탈퇴할 때 Apple 토큰을 해지하지 못한다 |
| `kakao_admin_key` | 카카오디벨로퍼스에서 옛 키를 지운다. 바꿀 때까지 탈퇴할 때 카카오 연결을 해제하지 못한다 |
| `jwt_secret` | 바로 바꾼다. 가진 사람은 어느 회원의 토큰이든 만든다 |
| `grafana_admin_password` | 바로 바꾼다([monitoring.md](monitoring.md)의 "비밀번호 바꾸기"). Grafana는 맥미니 안에서만 열려 있다 |
| `loki_tls_key` | 바로 바꾼다([monitoring.md](monitoring.md)의 "인증서 바꾸기"). 맥미니의 컨테이너에서만 Loki와 Prometheus에 닿는다 |
| `discord_alert_webhook`, `discord_dev_alert_webhook` | Discord에서 옛 웹훅을 지운다([alerts.md](alerts.md)의 "웹훅 주소 바꾸기"). 가진 사람은 그 채널(운영 장애, 개발 장애)에 글을 쓴다 |
| `discord_prod_deploy_webhook` | Discord에서 옛 웹훅을 지운다([prod-deploy.md](prod-deploy.md)의 "웹훅 주소 바꾸기"). 가진 사람은 운영 알림 채널에 글을 쓴다 |
| DB 비밀번호 셋 | 바로 바꾼다. DB는 서버 컨테이너의 주소에서 온 접속만 받는다 |
| IP 차단의 API 키 | 바로 바꾼다([block.md](block.md)의 "API 키 바꾸기"). 가진 사람은 차단 목록을 지우거나 회원의 IP를 차단한다 |
| 백업의 R2 키 | 바로 바꾼다([backup.md](backup.md)의 "R2 키 바꾸기"). 가진 사람은 암호화한 백업을 받고, 올린 지 7일이 지난 백업을 지운다. 푸는 키 없이는 열지 못한다 |
| 백업을 푸는 키 | 바로 바꾼다([backup.md](backup.md)의 "암호화 키 바꾸기"). R2 키나 Cloudflare 계정도 가진 사람은 지난 30일의 백업을 연다 |

## 모든 값에 같은 것
- [README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다.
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

## DB 비밀번호 셋
| 파일 | DB의 계정 | 서버를 다시 만듦 |
|---|---|---|
| `db_app_password` | `yakmeogeotgae_app` | 예 |
| `db_migration_password` | `yakmeogeotgae_migrator` | 예 |
| `postgres_password` | `postgres` | 아니오 |

`db_app_password`의 예다. 다른 값은 파일과 계정의 이름을 표대로 바꾼다. `ALTER ROLE … PASSWORD`로 바꾸지 않는다. 실행한 명령이 접속 기록([access-log.md](access-log.md))에 남아 새 비밀번호가 1년 넘게 보인다. `\password`는 비밀번호의 해시만 DB에 보낸다.
```bash
openssl rand -hex 32 > ~/yakmeogeotgae/secrets/db_app_password
yak exec -T db sh -c 'p=$(cat /run/secrets/db_app_password); printf "%s\n%s\n" "$p" "$p" | psql -U postgres -c "\password yakmeogeotgae_app"' < /dev/null
yak up -d --no-deps --force-recreate server
```
기대 결과: `Enter new password`와 `Enter it again`이 나오고 오류가 없다. 서버를 다시 만들었으면 위의 확인을 한다.

## 카카오와 Apple의 ID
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

## 앱 안내
앱이 열 때와 앞으로 올 때 읽는 값이다. 비밀 값은 아니지만 같은 방법으로 바꾼다. `~/yakmeogeotgae/env`에서 아래 값을 고친다. 줄이 없으면 더하고, 안내를 그만하려면 `=` 뒤를 비운다.

| 이름 | 값 | 올리기 전에 볼 것 |
|---|---|---|
| `IOS_MINIMUM_VERSION` | iOS 앱의 최소 버전. 예: `1.0.1` | App Store에서 그 버전을 받을 수 있다 |
| `ANDROID_MINIMUM_VERSION` | Android 앱의 최소 버전. 예: `1.0.0` | Google Play에서 그 버전을 받을 수 있다. 단계적 출시 중이면 아직 받지 못하는 사용자가 있다 |
| `TERMS_CHANGES_ON` | 이용약관이 바뀌는 날. 예: `2027-03-01` | 달력에 있는 날짜다. 서버를 다시 만든 때부터 안내한다. 그날이 지나도 스스로 빠지지 않아, 약관이 바뀐 뒤에 비운다 |

최소 버전보다 낮은 앱은 업데이트할 때까지 쓰지 못한다. 스토어에 없는 버전을 적으면 그 플랫폼의 모든 회원이 앱을 쓰지 못한다.

서버를 다시 만들기 전에 형식을 본다. 날짜의 형식이 틀리면 서버가 뜨지 않는다. 버전의 형식이 틀리면 서버는 뜨지만 앱이 업데이트를 요구하지 않는 경우가 있다.
```bash
grep -E '^((IOS|ANDROID)_MINIMUM_VERSION=([0-9]+(\.[0-9]+)*)?|TERMS_CHANGES_ON=([0-9]{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01]))?)$' ~/yakmeogeotgae/env
```
기대 결과: 고친 줄이 모두 나온다. 나오지 않은 줄은 형식이 틀렸다. `2027-02-30`처럼 달력에 없는 날짜는 나와도 서버가 뜨지 않는다.
```bash
yak up -d --no-deps --force-recreate server
```
위의 확인을 한 뒤 값을 본다.
```bash
curl -s http://127.0.0.1:8080/api/v1/app-notice
```
기대 결과: 적은 값이 `data`에 있고, 비운 값의 필드는 없다. 다르거나 잘못 올렸으면 값을 고치거나 비우고 이 순서를 다시 한다.

## jwt_secret
모든 회원이 로그아웃되고, 다시 로그인해야 한다.
```bash
openssl rand -base64 48 > ~/yakmeogeotgae/secrets/jwt_secret
yak up -d --no-deps --force-recreate server
```
기대 결과: 위의 확인과 같다.

## kakao_admin_key
1. 카카오디벨로퍼스에서 이 앱의 [앱] > [어드민 키]에 운영의 새 키를 만든다. 개발 서버의 키와 따로 만든다. 대표 키는 지우지 못하므로 대표 키로 정하지 않는다.

   | 설정 | 값 |
   |---|---|
   | 사용 가능 API | "특정 API 사용 가능"에서 "카카오 로그인"만 고른다. 연결 해제가 여기에 들어 있고, 연결 해제만 따로 고르지는 못한다 |
   | 호출 허용 IP 설정 | 등록하지 않는다. 등록하면 맥미니의 공인 IP가 바뀐 뒤의 연결 해제가 모두 실패한다 |

2. 키를 붙여 넣고 Enter와 Ctrl-D를 누른다.
   ```bash
   cat > ~/yakmeogeotgae/secrets/kakao_admin_key
   ```
   확인:
   ```bash
   sed 's/.*/header = "Authorization: KakaoAK &"/' ~/yakmeogeotgae/secrets/kakao_admin_key | curl -s -o /dev/null -w '%{http_code}\n' -K - 'https://kapi.kakao.com/v1/user/ids?limit=1'
   ```
   기대 결과: `200`이 나온다. 다른 값이 나오면 키와 "사용 가능 API"가 1과 같은지 본다.
3. 서버를 다시 만들고 위의 확인을 한다. 키가 비었거나 키에 공백이 있으면 서버가 뜨지 않는다. 틀린 키로는 서버가 뜨지만, 탈퇴할 때 카카오 연결을 해제하지 못한다.
   ```bash
   yak up -d --no-deps --force-recreate server
   ```
4. 카카오디벨로퍼스에서 운영의 옛 키를 지운다. 개발 서버의 키도 같은 화면에 있다.

## apple_private_key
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

## firebase_credentials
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

## tunnel_token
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
