# 개발 서버

운영과 같은 맥미니에서 컨테이너, DB, 네트워크, 터널, 비밀 값을 나눠 돈다. DB를 백업하지 않는다. 이 파일의 `yak`는 운영, `yakdev`는 개발 서버다([README](../README.md)의 "셸을 열 때마다").

## 개발 서버의 배포
서버나 설정을 바꾼 PR을 `develop`에 병합하면 GitHub Actions(`.github/workflows/cd-dev.yml`)가 CI가 통과한 뒤 이미지를 GHCR에 올리고, 맥미니의 launchd가 5분마다 `yakdev-deploy --auto`로 새 버전을 배포한다. 새 버전이 90초 안에 `UP`이 되지 않으면 이전 버전으로 되돌린다. 결과는 Discord로 온다.

자동 배포는 밤 11시 50분부터 0시 10분까지, 서버 컨테이너를 멈췄을 때, 고정했을 때는 배포하지 않는다.

| 명령 | 하는 일 |
|---|---|
| `yakdev-deploy <SHA>` | 그 커밋의 버전을 배포한다. 고정 중이어도 배포한다 |
| `yakdev-deploy --pin` | 자동 배포를 쉬게 한다. 배포하는 중이면 끝날 때까지 기다린다 |
| `yakdev-deploy --unpin` | 자동 배포를 다시 켠다 |
| `yakdev-deploy --auto` | launchd가 쓴다. 사람은 5분을 기다리지 않을 때만 쓴다 |

### 알림을 받았을 때
배포·개발 채널의 알림이다. 개발 장애 채널의 알림은 [alerts.md](alerts.md)의 "알림마다 할 일"을 본다.

| 알림 | 할 일 |
|---|---|
| 개발 서버에 배포했습니다 | 없다 |
| 운영 서버에 배포했습니다 | [prod-deploy.md](prod-deploy.md)의 "알림을 받았을 때"를 본다 |
| 되돌렸습니다 | 개발 서버는 이전 버전으로 돈다. 기록의 `뜨지 않았다` 아래에 그 버전의 서버와, 설정이 바뀐 nginx나 DB의 마지막 로그가 50줄씩 있다. 원인을 고친 PR을 병합한다. 코드가 아니라 맥미니의 문제였으면 "손으로 배포하기"로 같은 SHA를 다시 배포한다 |
| 개발 서버가 멈춰 있습니다 | `yakdev ps -a`와 `yakdev logs --tail 50 server db`를 본다. 마이그레이션이 원인이면 고친 PR을 병합하거나 "DB 비우기"를 한다. 서버가 `Created`면 자동 배포가 쉬므로, 고친 버전을 "손으로 배포하기"로 배포한다 |
| 이미지를 받지 못했습니다 | 같은 SHA로는 한 번만 온다. 자동 배포가 5분마다 다시 받는다. 기록의 오류와 패키지가 공개인지("자동 배포 켜기"의 3) 본다 |
| CI가 실패했거나 이미지를 만들지 못했습니다 | 알림의 주소에서 실패한 단계를 본다. GitHub의 문제였으면 Re-run failed jobs를 누른다. `Previous version check`가 `이전 버전 …이 뜨지 않는다`로 실패했으면 이번에 병합한 마이그레이션의 파일을 고친 PR을 병합한다. 이미지를 만들지 않아 아직 어느 서버에도 적용되지 않은 파일이다. 로그에 `Detected applied migration not resolved locally`가 있으면 파일 이름의 일시를 지금으로 바꾸고, `Schema validation`이 있으면 `.claude/rules/conventions.md`의 "마이그레이션"에 맞게 고친다 |
| IP를 자동으로 차단했습니다 | 운영이나 개발 서버의 접속 로그에서 찾은 IP를 차단했다. 이유가 모르는 경로면 없다. 앱이나 사람이 쓰는 경로면 잘못 차단한 것이라 [block.md](block.md)의 "차단한 IP 보기"에서 그 IP를 찾아 "풀기"를 한다. 이유가 요청의 횟수뿐이면 여러 회원이 함께 쓰는 통신사의 IP인 경우가 있다. [block.md](block.md)의 "요청이 많은 IP 찾기"의 둘째 조회로 그 IP가 부른 경로를 보고, 앱의 요청이면 "풀기"를 한다 |

### 손으로 배포하기
밤 11시 50분부터 0시 10분까지는 하지 않는다([secrets.md](secrets.md)의 "모든 값에 같은 것"). 손으로 하는 배포는 시각을 보지 않는다. 시작한 배포는 Ctrl-C로 멈추지 않고, 확인과 되돌리기까지 마친다.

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

### 버전을 지정해 되돌리기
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

### 기록 보기
```bash
tail -50 ~/Library/Logs/yakmeogeotgae-dev-deploy.log
ls ~/yakmeogeotgae/dev/deploy
```
기대 결과: 배포마다 `배포한다`와 `배포했다` 또는 `되돌렸다`가 있다. 할 일이 없는 확인은 기록하지 않는다. 고정 중이면 `pinned`가 있다. `failed`는 되돌린 SHA의 목록이고, 자동 배포는 그 SHA를 다시 배포하지 않는다.

병합했는데 10분이 지나도 배포되지 않고 알림도 없으면 아래를 차례로 본다.

| 볼 것 | 뜻 |
|---|---|
| 저장소의 Actions > CD (dev) | 그 커밋의 실행이 없으면 서버나 설정을 바꾸지 않은 PR이다 |
| 기록의 `GitHub에서 마지막 버전을 읽지 못했다` | 5분마다 다시 읽는다. 계속 나오면 맥미니의 인터넷과 GitHub의 상태를 본다 |
| `pinned` | 고정 중이다 |
| `yakdev ps -a` | 서버가 `Exited`나 `Created`면 자동 배포가 쉰다 |
| "자동 배포 켜기"의 6에 있는 `launchctl print` | 출력이 없으면 등록되지 않았다 |

### 웹훅 주소 바꾸기
주소를 아는 사람은 채널에 글을 쓴다. 유출되면 Discord에서 옛 웹훅을 먼저 지운다. 새 웹훅으로 "자동 배포 켜기"의 1과 2를 다시 한다. IP 차단과 운영의 배포도 같은 파일을 읽어 따로 바꿀 것이 없다.

확인: 2의 확인과 같다.

## 멈추고 켜기
멈추면 개발 장애 채널에 알림이 온다([alerts.md](alerts.md)).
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

## DB 비우기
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

## 비밀 값 바꾸기
[secrets.md](secrets.md)의 "모든 값에 같은 것"을 따르고, 명령은 아래의 것만 쓴다. secrets.md의 명령은 운영의 비밀 값을 덮어쓴다. 유출된 경우에는 [secrets.md](secrets.md)의 "유출된 때"에 있는 먼저 할 일을 개발용 Firebase 프로젝트, 개발 서버의 터널, 개발 서버의 카카오 어드민 키, 개발 서버의 Apple 키(`~/yakmeogeotgae/dev/env`의 `APPLE_KEY_ID`)에 한다. 운영의 카카오 어드민 키와 Apple 키도 같은 화면에 있다.

서버를 다시 만든 뒤의 확인:
```bash
yakdev ps -a --format '{{.Service}} {{.Status}}'
curl -s http://127.0.0.1:8081/actuator/health
for file in ~/yakmeogeotgae/dev/secrets/*; do cmp -s $file ~/yakmeogeotgae/secrets/${file:t} && echo "운영과 같음: ${file:t}"; done
```
기대 결과: `server`의 `Up` 시간이 방금부터이고 `{"status":"UP"}`이 나온다. `운영과 같음`이 나오지 않는다.

### DB 비밀번호 셋
`db_app_password`의 예다. 다른 값은 파일과 계정의 이름을 [secrets.md](secrets.md)의 "DB 비밀번호 셋"에 있는 표대로 바꾼다. 경로와 `yakdev`는 바꾸지 않는다.
```bash
openssl rand -hex 32 > ~/yakmeogeotgae/dev/secrets/db_app_password
yakdev exec -T db sh -c 'p=$(cat /run/secrets/db_app_password); printf "%s\n%s\n" "$p" "$p" | psql -U postgres -c "\password yakmeogeotgae_app"' < /dev/null
yakdev up -d --no-deps --force-recreate server
```
기대 결과: `Enter new password`와 `Enter it again`이 나오고 오류가 없다. 서버를 다시 만들었으면 위의 확인을 한다.

### 카카오와 Apple의 ID
카카오 앱 ID와 Apple의 앱 ID, Team ID는 운영과 같은 값이라, 바꿀 때 두 파일을 함께 고치고 두 서버를 다시 만든다. 운영은 [secrets.md](secrets.md)의 "카카오와 Apple의 ID"로 한다. 개발 서버는 `~/yakmeogeotgae/dev/env`를 고친 뒤 아래를 실행한다.
```bash
grep -nE 'placeholder|^KAKAO_APP_ID=1$' ~/yakmeogeotgae/dev/env
yakdev up -d --no-deps --force-recreate server
```
기대 결과: 모두 실제 값이면 `grep`의 출력이 없다. 서버는 위의 확인과 같다.

### 앱 안내
운영과 다른 값을 둬도 된다. 값과 올리기 전에 볼 것은 [secrets.md](secrets.md)의 "앱 안내"에 있는 표와 같다. `~/yakmeogeotgae/dev/env`를 고친 뒤 형식을 본다.
```bash
grep -E '^((IOS|ANDROID)_MINIMUM_VERSION=([0-9]+(\.[0-9]+)*)?|TERMS_CHANGES_ON=([0-9]{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01]))?)$' ~/yakmeogeotgae/dev/env
```
기대 결과: 고친 줄이 모두 나온다. 나오지 않은 줄은 형식이 틀렸다.
```bash
yakdev up -d --no-deps --force-recreate server
```
위의 확인을 한 뒤 값을 본다.
```bash
curl -s http://127.0.0.1:8081/api/v1/app-notice
```
기대 결과: 적은 값이 `data`에 있고, 비운 값의 필드는 없다.

### jwt_secret
개발 서버의 모든 회원이 로그아웃되고, 다시 로그인해야 한다.
```bash
openssl rand -base64 48 > ~/yakmeogeotgae/dev/secrets/jwt_secret
yakdev up -d --no-deps --force-recreate server
```
기대 결과: 위의 확인과 같다.

### kakao_admin_key
1. [secrets.md](secrets.md)의 "kakao_admin_key" 1로 개발 서버의 새 키를 만든다. 카카오 앱은 운영과 같고 키만 다르다.
2. 키를 붙여 넣고 Enter와 Ctrl-D를 누른다.
   ```bash
   cat > ~/yakmeogeotgae/dev/secrets/kakao_admin_key
   ```
   확인:
   ```bash
   sed 's/.*/header = "Authorization: KakaoAK &"/' ~/yakmeogeotgae/dev/secrets/kakao_admin_key | curl -s -o /dev/null -w '%{http_code}\n' -K - 'https://kapi.kakao.com/v1/user/ids?limit=1'
   ```
   기대 결과: `200`이 나온다. 다른 값이 나오면 키와 "사용 가능 API"가 1과 같은지 본다.
3. 서버를 다시 만들고 위의 확인을 한다.
   ```bash
   yakdev up -d --no-deps --force-recreate server
   ```
4. 카카오디벨로퍼스에서 개발 서버의 옛 키를 지운다.

### apple_private_key
1. [secrets.md](secrets.md)의 "apple_private_key" 1로 새 키를 만들고 `.p8` 파일을 받는다.
2. 파일의 내용을 붙여 넣고 Enter와 Ctrl-D를 누른다.
   ```bash
   cat > ~/yakmeogeotgae/dev/secrets/apple_private_key
   ```
3. `~/yakmeogeotgae/dev/env`의 `APPLE_KEY_ID`를 새 키의 ID로 고친다. 가짜 키를 처음 실제 키로 바꾸는 경우에는 "카카오와 Apple의 ID"도 한다.
4. 서버를 다시 만들고 위의 확인을 한다. 키를 읽지 못하면 서버가 뜨지 않는다.
   ```bash
   yakdev up -d --no-deps --force-recreate server
   ```
5. Apple 개발자 화면에서 개발 서버의 옛 키를 지운다.

### firebase_credentials
개발용 Firebase 프로젝트의 키다. 비밀번호 관리자에는 운영과 다른 항목으로 넣는다.

1. 개발용 Firebase 프로젝트에서 [secrets.md](secrets.md)의 "firebase_credentials" 1로 키 파일을 만든다.
2. 노트북에서 키 파일이 맞는지 본다.
   ```bash
   jq -r .project_id <키 파일>
   ```
   기대 결과: 개발용 Firebase 프로젝트의 ID가 나온다. 다르면 1을 다시 한다.

   노트북에서 키 파일을 보내고 원본과 비교한다.
   ```bash
   ssh <맥미니> 'umask 077; cat > ~/yakmeogeotgae/dev/secrets/firebase_credentials' < <키 파일>
   ssh <맥미니> 'cat ~/yakmeogeotgae/dev/secrets/firebase_credentials' | cmp - <키 파일> && echo same
   ```
   기대 결과: `same`이 나온다. 나오지 않으면 서버를 다시 만들지 않고 다시 보낸다.
3. [secrets.md](secrets.md)의 "firebase_credentials" 3으로 비밀번호 관리자에 넣고 키 파일을 지운다.
4. 서버를 다시 만들고 위의 확인을 한다. 키를 읽지 못하면 서버가 뜨지 않는다.
   ```bash
   yakdev up -d --no-deps --force-recreate server
   ```
5. Google Cloud 콘솔의 개발용 프로젝트에서 IAM > 서비스 계정 > 키의 옛 키를 지운다.

### tunnel_token
1. 개발 서버의 터널에서 [secrets.md](secrets.md)의 "tunnel_token" 1로 토큰을 바꾼다.
2. 새 토큰을 붙여 넣고 Enter와 Ctrl-D를 누른 뒤, 터널을 다시 만든다.
   ```bash
   cat > ~/yakmeogeotgae/dev/secrets/tunnel_token
   ```
   ```bash
   yakdev up -d --no-deps --force-recreate tunnel
   ```
3. 확인:
   ```bash
   yakdev logs tunnel | grep 'Registered tunnel connection'
   curl -si https://api-dev.<도메인>/actuator/health
   ```
   기대 결과: 연결의 기록이 나오고, 200과 `{"status":"UP"}`이 나온다.

## 처음 구축
처음 한 번 한다. [README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다.

### 1. 폴더와 저장소
```bash
mkdir -m 700 ~/yakmeogeotgae/dev ~/yakmeogeotgae/dev/secrets
git clone https://github.com/yakmeogeotgae/backend.git ~/yakmeogeotgae/dev/repo
```
확인:
```bash
git -C ~/yakmeogeotgae/dev/repo status -sb
```
기대 결과: `## develop...origin/develop` 한 줄이 나온다.

### 2. 비밀 값 파일
운영의 파일을 복사하지 않고 새로 만든다. DB 비밀번호 셋과 `jwt_secret`은 새로 만들고, `tunnel_token`은 5단계에서 받을 때까지 가짜 값을 둔다.
```bash
for name in postgres_password db_app_password db_migration_password; do openssl rand -hex 32 > ~/yakmeogeotgae/dev/secrets/$name; done
openssl rand -base64 48 > ~/yakmeogeotgae/dev/secrets/jwt_secret
echo placeholder > ~/yakmeogeotgae/dev/secrets/tunnel_token
```

`kakao_admin_key`는 이 파일의 "비밀 값 바꾸기"의 "kakao_admin_key" 1과 2로, `apple_private_key`는 "apple_private_key" 1과 2로, `firebase_credentials`는 "firebase_credentials" 1부터 3까지로 넣는다. 준비되지 않은 키는 서버가 뜨는 가짜 값을 넣는다. 가짜 값으로는 카카오 연결 해제, Apple 토큰 해지, 푸시가 되지 않는다.
```bash
echo placeholder-dev > ~/yakmeogeotgae/dev/secrets/kakao_admin_key
```
```bash
openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -pkeyopt ec_param_enc:named_curve -out ~/yakmeogeotgae/dev/secrets/apple_private_key
```
```bash
key=$(openssl genrsa 2048 2>/dev/null | openssl pkcs8 -topk8 -nocrypt | awk '{printf "%s\\n",$0}')
print -r -- "{\"type\":\"service_account\",\"project_id\":\"placeholder\",\"private_key_id\":\"placeholder\",\"private_key\":\"$key\",\"client_email\":\"placeholder@placeholder.iam.gserviceaccount.com\",\"client_id\":\"0\",\"token_uri\":\"https://oauth2.googleapis.com/token\"}" > ~/yakmeogeotgae/dev/secrets/firebase_credentials
unset key
```

확인:
```bash
stat -f '%Lp %Su %z %N' ~/yakmeogeotgae/dev/secrets ~/yakmeogeotgae/dev/secrets/*
for file in ~/yakmeogeotgae/dev/secrets/*; do cmp -s $file ~/yakmeogeotgae/secrets/${file:t} && echo "운영과 같음: ${file:t}"; done
```
기대 결과: 폴더는 700, 파일 여덟은 600이고 크기가 0인 파일이 없다. `운영과 같음`이 나오지 않는다.

### 3. 환경 변수 파일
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
yakdev config --format json | grep -m1 '"name"'
```
기대 결과: 600이고 주인은 서버 전용 사용자다. `SECRETS_DIR`은 `dev/secrets`로 끝난다. `ok`와 `"name": "yakmeogeotgae-dev"`가 나온다.

### 4. Compose 띄우기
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

### 5. Cloudflare
1. [setup.md](setup.md)의 "6. Cloudflare"의 3처럼 개발 서버의 터널을 새로 만들고, 토큰을 비밀번호 관리자에 넣는다. 운영의 터널에 주소를 더하지 않는다.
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

### 6. 접속 확인
노트북에서 실행한다. IP 차단을 켠 뒤에는 예외 IP에서만 실행한다([block.md](block.md)의 "예외 IP 적기").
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

접속 로그는 맥미니에서 개발 서버는 `yakdev logs --no-log-prefix --since 5m nginx`로, 운영은 `yak logs --no-log-prefix --since 5m nginx`로 본다. 노트북의 공인 IP는 [setup.md](setup.md)의 "7. 접속 확인"에 있는 명령으로 본다.

## 자동 배포 켜기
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
   git -C ~/yakmeogeotgae/dev/repo fetch -q origin develop &&
     git -C ~/yakmeogeotgae/dev/repo show origin/develop:deploy/deploy.sh > ~/.local/bin/yakdev-deploy.new &&
     chmod 700 ~/.local/bin/yakdev-deploy.new &&
     mv ~/.local/bin/yakdev-deploy.new ~/.local/bin/yakdev-deploy &&
     git -C ~/yakmeogeotgae/dev/repo show origin/develop:deploy/dev/yakmeogeotgae-dev-deploy.plist > ~/Library/LaunchAgents/yakmeogeotgae-dev-deploy.plist
   ```
   확인:
   ```bash
   command -v yakdev-deploy
   git -C ~/yakmeogeotgae/dev/repo show origin/develop:deploy/deploy.sh | cmp - ~/.local/bin/yakdev-deploy && echo same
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
