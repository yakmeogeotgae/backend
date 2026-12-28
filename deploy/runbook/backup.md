# 백업과 복구

맥미니의 launchd가 매시 5분에 `yak-backup`으로 운영 DB를 통째로 읽어 `age`의 공개 키로 암호화하고, Cloudflare R2의 버킷 `yakmeogeotgae-backup`에 `<연-월-일>T<시분초>.dump.age`로 올린다. 이름의 시각은 한국 시간이다. R2는 올린 지 7일이 안 된 백업의 삭제와 덮어쓰기를 거절하고, 30일이 지난 백업을 지운다. 개발 서버의 DB, 로그, 지표는 백업하지 않는다.

- 푸는 키는 노트북의 비밀번호 관리자에만 둔다. 맥미니에 절대 두지 않는다. 푸는 키를 잃으면 백업을 열지 못한다.
- 백업이 2시간 동안 성공하지 않으면 "백업이 멈춤"의 알림이 온다([alerts.md](alerts.md)). 실패한 이유는 "기록 보기"로 본다.
- 되살리면 길게는 마지막 백업 뒤 1시간의 기록이 없어진다. 백업 뒤에 로그인한 회원은 다시 로그인하고, 백업 뒤에 탈퇴한 회원과 삭제한 가족이 다시 생긴다.

이 파일의 `yak`는 운영이다. 새 셸에서는 [README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다. 실행하지 않으면 `yak stop server`가 실패해도 `yak-backup`은 성공한다.

## 되살리기
맥미니와 DB 컨테이너가 살아 있는 경우의 순서다. 맥미니를 새로 마련한 경우에는 "새 맥미니에서 되살리기"를 한다. 서버를 멈춘 동안 요청이 실패한다. [secrets.md](secrets.md)의 "모든 값에 같은 것"의 시각을 피한다.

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
   | 배포한 뒤 두 버전이 모두 뜨지 않음 | 배포 직전의 백업. 찾는 명령은 [prod-deploy.md](prod-deploy.md)의 "두 버전이 모두 뜨지 않을 때"의 2에 있다 |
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
   version=<버전>
   config=$(mktemp -d) && echo '{"auths":{"ghcr.io":{}}}' > $config/config.json
   docker --config $config -H "$(docker context inspect --format '{{.Endpoints.docker.Host}}')" pull -q ghcr.io/yakmeogeotgae/server:$version
   (umask 022 && git -C ~/yakmeogeotgae/repo fetch -q --tags origin main && git -C ~/yakmeogeotgae/repo checkout -q --detach $version)
   sed -i '' "s|^SERVER_IMAGE=.*|SERVER_IMAGE=ghcr.io/yakmeogeotgae/server:$version|" ~/yakmeogeotgae/env
   git -C ~/yakmeogeotgae/repo describe --tags
   ```
   기대 결과: 이미지의 이름과 `<버전>`이 나온다. 맥미니에 저장된 GHCR 로그인은 다른 서비스의 것이라 빈 설정으로 받는다. 서버를 켠 뒤 `main`에 배포한 적이 없는 더 높은 버전이 있으면 자동 배포가 그 버전을 배포한다.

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

## DB가 뜨지 않을 때 되살리기
맥미니는 살아 있고 DB의 파일이 깨져 `db`가 계속 다시 시작하는 경우의 순서다. "되살리기"의 1로 백업과 서버를 먼저 멈춘다.

1. 원인을 본다.
   ```bash
   yak logs --tail 20 db
   df -h ~
   ```
   디스크에 빈 곳이 없거나 설정을 바꾼 뒤부터 뜨지 않으면 파일이 깨진 것이 아니다. 그 원인을 고치고 `yak up -d db`로 켠다. `db`가 `Up`이 되면 `yak up -d`로 서버를 켜고 "백업 켜기"의 11로 백업을 다시 켠다. 2부터는 하지 않는다.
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

## 새 맥미니에서 되살리기
맥미니의 디스크가 고장 나 DB가 없는 경우의 순서다. 로그도 없어 되살아난 탈퇴 회원을 찾지 못한다.

1. [setup.md](setup.md)의 1부터 4까지 한다. 2의 비밀 값은 새로 만들지 않고 비밀번호 관리자의 것을 넣는다. `jwt_secret`을 새로 만들면 모든 회원이 로그아웃된다.
2. DB만 띄운다.
   ```bash
   yak up -d db
   yak ps -a --format '{{.Service}} {{.Status}}'
   ```
   기대 결과: `db`가 `Up … (healthy)`다.
3. "되살리기"의 2부터 6까지 한다. 2에서 1의 백업은 없으니 마지막 백업을 고른다. 6의 `yakmeogeotgae_old`는 빈 DB라 수가 나오지 않는다.
4. "되살리기"의 8로 빈 `yakmeogeotgae_old`를 지운다.
5. [setup.md](setup.md)의 7로 접속을 확인한다.
6. "백업 켜기"의 6부터 한다. R2 키는 비밀번호 관리자의 것을 넣는다.
7. 운영의 자동 배포([prod-deploy.md](prod-deploy.md)의 "자동 배포 켜기"), 개발 서버([dev-server.md](dev-server.md)), 수집기([monitoring.md](monitoring.md)), IP 차단([block.md](block.md))을 다시 만든다. 수집기보다 [access-log.md](access-log.md)의 "기록 켜기"의 1과 2를 먼저 한다.

## 되살아난 탈퇴 회원 찾기
백업의 시각 뒤에 탈퇴한 회원은 되살린 DB에 다시 있다. Grafana의 Explore에서 기간을 백업 이름의 시각부터 서버를 멈춘 시각까지로 고르고 아래를 조회한다([monitoring.md](monitoring.md)의 "노트북에서 접속하기").
```
{env="prod", service="server"} |= "[MemberService] 탈퇴"
```
기대 결과: 그동안 탈퇴한 회원마다 `memberId=<id>`가 있는 로그가 한 건 나온다. 없으면 되살아난 회원이 없다. 찾은 회원의 처리는 담당자가 정한다. 삭제한 가족은 찾지 않는다. 가족장이 다시 지울 때까지 남는다.

## 기록 보기
```bash
tail -20 ~/Library/Logs/yakmeogeotgae-backup.log
```
기대 결과: 시각마다 `백업했다`가 한 줄 있다. 마지막 `백업했다`가 1시간보다 앞이면 그 뒤의 백업이 없는 것이다. 실패한 백업은 다시 하지 않고 다음 매시 5분의 백업을 기다린다. 실패의 바로 윗줄에 도구의 오류가 있다. R2가 거절한 실패에는 없고 HTTP의 값만 있다.

| 기록 | 할 일 |
|---|---|
| `백업했다` | 없다 |
| `DB를 읽거나 암호화하지 못했다` | 종료 값의 뒤가 0이 아니면 디스크에 빈 곳이 있는지 보고, "백업 켜기"의 6에 있는 확인을 한다. 앞만 0이 아니면 `yak ps -a`로 DB가 떠 있는지 본다 |
| `R2에 올리지 못했다` | HTTP가 `000`이면 맥미니의 인터넷, Cloudflare의 상태, `env`의 `ACCOUNT_ID`를 본다. `400`, `401`, `403`이면 "백업 켜기"의 6에 있는 확인을 하고, Cloudflare에 그 키가 있는지 본다. 모두 맞는데 `400`이면 올리는 도중에 파일이 깨진 것이라 다음 시각의 백업을 본다. `409`면 같은 이름의 백업이 이미 있다 |
| `다른 백업이 돌고 있다` | 손으로 한 백업과 겹친 것이다. 다음 시각에도 나오면 `pgrep -fl yak-backup`으로 멈춘 백업을 찾는다 |
| `env 파일을 읽지 못했다`, `r2_key 파일을 읽지 못했다`, `폴더가 없다` | "백업 켜기"의 6을 한다 |
| `암호화한 파일의 해시를 구하지 못했다` | 바로 윗줄의 오류를 본다 |
| `성공한 시각을 적지 못했다` | 백업은 성공했다. `~/yakmeogeotgae/metrics` 폴더가 있는지 본다([monitoring.md](monitoring.md)의 "지표 스크립트 설치하기"). 그대로 두면 2시간 뒤에 "백업이 멈춤"의 알림이 온다 |

지난 시각의 기록이 없으면 launchd의 상태를 본다.
```bash
launchctl print gui/$(id -u)/yakmeogeotgae-backup | grep -m 1 'state ='
```

| 결과 | 할 일 |
|---|---|
| `state = running` | 앞의 백업이 끝나지 않은 것이다. Docker가 응답하지 않으면 끝나지 않고, launchd는 그동안 새 백업을 시작하지 않는다. `docker ps`가 응답하는지 본 뒤 `launchctl kickstart -k gui/$(id -u)/yakmeogeotgae-backup`으로 끊고 다시 백업한다 |
| `state = not running` | 그 시각에 맥미니가 꺼져 있었는지 본다 |
| `Could not find service` | 등록되지 않은 것이다. "백업 켜기"의 11을 한다 |

## R2 키 바꾸기
1. 유출된 경우에는 R2 Object Storage의 Account Details > Manage API Tokens에서 옛 키를 먼저 지운다(`...` > Delete). 새 키를 넣을 때까지 백업이 실패한다.
2. "백업 켜기"의 4로 새 키를 만들고 비밀번호 관리자에 넣는다.
3. 맥미니에서 "백업 켜기"의 6에 있는 `cat > ~/yakmeogeotgae/backup/r2_key`로 새 키를 넣는다.
4. "백업 켜기"의 8로 확인한다. 맥미니의 계정이 뚫린 경우에는 3과 4 대신 "백업 켜기"의 6부터 10까지 한다. 뚫은 사람이 `env`의 공개 키를 바꿔 두었으면, `백업했다`가 나와도 그 백업은 푸는 키로 열리지 않는다.
5. 옛 키를 지운다. 유출된 경우에는 버킷에 모르는 파일이 있거나 7일보다 오래된 백업이 사라졌는지 본다.

## 암호화 키 바꾸기
옛 키로 잠근 백업은 R2에 30일 동안 남는다. 다시 잠그지 못하고, 7일 동안은 지우지도 못한다.

1. "백업 켜기"의 5로 새 키를 만든다. 비밀번호 관리자에는 새 항목으로 넣고, 옛 푸는 키는 지우지 않는다.
2. "백업 켜기"의 6에서 공개 키를 보내는 명령과 계정 ID를 적는 명령으로 `env`를 다시 만든다.
3. "백업 켜기"의 8과 10으로 새 백업이 새 푸는 키로 열리는지 본다.
4. 30일 뒤에 비밀번호 관리자에서 옛 푸는 키를 지운다. 그 전에 지우면 옛 백업을 열지 못한다.
5. 푸는 키가 유출된 경우에는 "R2 키 바꾸기"도 한다. 옛 백업은 R2 키나 Cloudflare 계정도 가진 사람이 연다.

## 백업 멈추기
멈춘 동안의 백업은 없다. 다시 켜는 명령은 "백업 켜기"의 11이다.
```bash
launchctl bootout gui/$(id -u)/yakmeogeotgae-backup
```
확인: "백업 켜기"의 11에 있는 `launchctl print`가 `Could not find service`를 낸다.

## 백업 켜기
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
   서버 전용 사용자로 폴더를 만든다. [README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다.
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
   git -C ~/yakmeogeotgae/repo fetch -q origin main &&
     git -C ~/yakmeogeotgae/repo show origin/main:deploy/backup/backup.sh > ~/.local/bin/yak-backup.new &&
     chmod 700 ~/.local/bin/yak-backup.new &&
     mv ~/.local/bin/yak-backup.new ~/.local/bin/yak-backup &&
     git -C ~/yakmeogeotgae/repo show origin/main:deploy/backup/yakmeogeotgae-backup.plist > ~/Library/LaunchAgents/yakmeogeotgae-backup.plist
   ```
   확인:
   ```bash
   git -C ~/yakmeogeotgae/repo show origin/main:deploy/backup/backup.sh | cmp - ~/.local/bin/yak-backup && echo same
   plutil -lint ~/Library/LaunchAgents/yakmeogeotgae-backup.plist
   ```
   기대 결과: `same`과 `OK`가 나온다.
8. 손으로 한 번 백업한다.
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
