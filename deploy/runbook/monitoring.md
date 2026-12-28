# 로그와 지표 보기

Loki가 운영과 개발 서버의 로그를 함께 보관하고, Grafana로 찾는다. nginx의 로그는 92일, 서버의 로그는 30일이 지나면 지워진다. 운영자의 접속 기록은 [access-log.md](access-log.md)에 있다. DB의 다른 로그와 터널의 로그는 모으지 않아 `yak logs`로 본다.

Prometheus가 운영과 개발 서버, 이 서비스의 컨테이너, 맥미니의 지표를 30일 보관하고, Grafana의 화면 `서버`로 본다. 서버의 지표는 Alloy가 30초마다 읽는다. 컨테이너와 맥미니의 지표는 맥미니의 launchd가 1분마다 `yak-metrics`로 재서 `~/yakmeogeotgae/metrics`에 적고, Alloy가 그 파일을 읽는다.

이 파일의 `yak`는 운영, `yakmon`은 수집기다([README](../README.md)의 "셸을 열 때마다").

## 노트북에서 접속하기
노트북에서 실행하고, 로그를 보는 동안 SSH를 끊지 않는다.
```bash
ssh -L 8082:127.0.0.1:8082 <맥미니>
```
브라우저에서 `http://localhost:8082`를 열고 사용자 `admin`과 비밀번호 관리자의 비밀번호로 로그인한다. 왼쪽 메뉴의 Explore에서 데이터 소스가 `Loki`인지 보고, 오른쪽의 Builder를 Code로 바꿔 조회를 적고 Run query를 누른다.

| 라벨 | 값 |
|---|---|
| `env` | `prod`(운영), `dev`(개발 서버). `ssh`에는 없다 |
| `service` | `server`, `nginx`, `db`(운영 DB의 관리자 계정), `ssh`(맥미니의 SSH 접속) |

확인: 아래의 조회에 방금 부른 `/actuator/health`가 나온다.
```
{env="prod", service="nginx"}
```

지표는 왼쪽 메뉴의 Dashboards에서 `서버`를 연다. 맨 위의 `서버`에서 운영과 개발 서버를 고르고, `경로`에서 볼 API를 고른다. 화면은 요청, 서버, DB 연결, 컨테이너, 맥미니의 순서다. 맥미니의 값은 어느 서버를 골라도 같다. 화면에서 고친 것은 저장되지 않는다. 바꾸려면 `deploy/monitoring/grafana/dashboards/server.json`을 고친다.

확인: 운영을 고르면 "요청 수"에 `GET /actuator/health`가 있고, "컨테이너 메모리"에 `server`, `nginx`, `db`, `tunnel`과 그 상한이 있고, 맥미니의 메모리, CPU, 디스크에 값이 있다.

## 추적 id로 찾기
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

## 알림이 안 왔다는 문의를 받았을 때
서버는 푸시를 보낼 때마다 결과를 로그 한 줄로 남긴다. 알림이 와야 했던 때를 기간으로 고르고, 그 가족의 id로 조회한다. id 뒤의 쉼표를 빼면 3을 찾을 때 30도 나온다.
```
{env="prod", service="server"} |= "[NotificationSender]" |= "familyId=<가족 id>,"
```
기대 결과: `[NotificationSender] 알림 발송 - type=DOSE_DUE, familyId=3, tokens=3, successes=2, deleted=1`처럼 나온다. `type`은 알림의 종류, `tokens`는 보낸 기기의 수, `successes`는 FCM이 받은 기기의 수, `deleted`는 등록이 해제되어 서버가 등록을 지운 기기의 수다.

| 로그 | 뜻 |
|---|---|
| 그 시각에 결과 로그가 없다 | 미복용 알림(`DOSE_DUE`, `DOSE_MISSED`)은 확인이 밀리면 5분까지 늦게 가므로 5분 뒤까지 본다. 그래도 없으면 보내지 않았다. 보낼 알림이 없었거나, 대기가 가득 차 버렸거나(`알림 작업 버림`), 예외가 났다(`비동기 작업 실패`). 예외가 난 경우에는 일부 기기에 이미 보냈을 수 있다 |
| `tokens=0` | 받을 구성원이 없거나, 받을 구성원에게 등록된 기기가 없다 |
| `successes`가 `tokens`보다 작다 | 차이만큼의 기기에 보내지 못했다. 같은 추적 id의 `알림 발송 실패` 가운데 `type`과 `familyId`가 같은 줄에 오류 코드가 있다. 코드마다 할 일은 [alerts.md](alerts.md)의 "푸시의 오류 코드"에 있다 |
| `successes`가 `tokens`와 같다 | FCM이 모두 받았다. 기기에 도착했는지는 서버가 모른다. 기기의 알림 설정과 인터넷을 확인한다 |

로그에는 누구의 기기인지가 없다. 그 가족의 회원마다 지금 등록된 기기를 DB에서 본다. 그 사이에 로그아웃했으면 보낸 때의 상태는 알 수 없다.
```bash
yak exec -T db psql -U postgres -d yakmeogeotgae -v ON_ERROR_STOP=1 <<'SQL'
SELECT family_member.member_id,
       count(device_token.id) AS tokens,
       string_agg(to_char(device_token.created_at, 'YYYY-MM-DD HH24:MI'), ', ' ORDER BY device_token.created_at) AS registered_at
FROM family_member
LEFT JOIN refresh_token ON refresh_token.member_id = family_member.member_id
LEFT JOIN device_token ON device_token.refresh_token_id = refresh_token.id
WHERE family_member.family_id = <가족 id> AND family_member.status = 'ACTIVE'
GROUP BY family_member.member_id
ORDER BY family_member.member_id;
SQL
```
기대 결과: 회원마다 한 줄이고, 등록된 기기의 수(`tokens`)와 기기마다 등록한 시각(`registered_at`)이 있다. `tokens`가 0인 회원은 알림을 받을 기기가 없다. 기기 토큰은 나오지 않는다.

## 로그가 들어오지 않을 때
`loki`가 `Up`이 아니면 원인을 고치고 `loki`만 먼저 켠다. `alloy`는 다시 시작하거나 다시 만들지 않는다. Loki가 멈춘 채 Alloy가 다시 시작하면 그동안의 로그가 Loki에 들어오지 않는다.
```bash
yakmon up -d --no-deps loki
```
확인: `yakmon ps -a`에서 `loki`가 `Up`이고, Grafana에 멈춘 동안의 로그가 있다. 밀린 로그는 길게는 5분 뒤에 들어온다.

원인을 모르면 아래를 차례로 본다.
```bash
yakmon ps -a --format '{{.Service}} {{.Status}}'
yakmon logs --since 1h alloy loki | grep -E 'level=(warn|error)' | tail -20
docker inspect yakmeogeotgae-{server,nginx,db}-1 yakmeogeotgae-dev-{server,nginx}-1 --format '{{.Name}} {{.HostConfig.LogConfig.Config}}'
```
기대 결과: `loki`와 `alloy`가 `Up`이고, 셋째 명령의 다섯 줄에 모두 `tag:{{.Name}}`이 있다. 없으면 이름표를 붙이기 전에 만든 컨테이너라 [secrets.md](secrets.md)의 "모든 값에 같은 것"의 시각을 피해 운영은 `yak up -d`, 개발 서버는 `yakdev up -d`로 다시 만든다. 그동안의 로그는 `yak logs`와 `yakdev logs`로 본다. 서버와 nginx는 3MB, DB는 30MB까지만 남는다.

SSH의 접속 기록만 없으면 맥미니에서 `tail -1 ~/yakmeogeotgae/access-log/ssh.log`를 본다. 방금 접속한 줄이 없으면 [access-log.md](access-log.md)의 "기록 켜기"의 1을 한다.

## 지표가 들어오지 않을 때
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

## 설정을 바꿨을 때
`deploy/monitoring/`의 파일이 바뀌면 받아서 컨테이너를 다시 만든다. 다시 만드는 동안의 로그와 지표는 다시 켠 뒤에 들어온다. Grafana는 끝나지 않은 장애를 다시 알린다([alerts.md](alerts.md)). `host-metrics.sh`나 `yakmeogeotgae-metrics.plist`가 바뀌었으면 "지표 스크립트 설치하기"도 한다. 폴더를 받은 뒤 운영 서버를 다시 만들 때는 먼저 "지표 켜기"의 3으로 이미지를 폴더와 같은 커밋으로 바꾼다.
```bash
(umask 022 && git -C ~/yakmeogeotgae/repo pull --ff-only)
stat -f '%Lp %z %N' ~/yakmeogeotgae/secrets/{grafana_admin_password,loki_tls_cert,loki_tls_key,discord_alert_webhook}
```
기대 결과: 수집기가 읽는 비밀 값 파일 넷이 모두 나온다. 없는 파일이 있으면 만든 뒤에 아래를 실행한다. 파일이 없이 다시 만들면 Grafana가 만들어지지 않고 Loki와 Prometheus가 멈춘 채 남는다. 그렇게 됐으면 파일을 만들고 아래를 다시 실행한다.
```bash
yakmon up -d --force-recreate
```
확인: "처음 띄우기"의 확인과 같다.

## 비밀번호 바꾸기
Grafana의 화면에서 바꾼 비밀번호는 컨테이너를 다시 만들면 파일의 것으로 돌아간다. 파일을 바꾸고 다시 만든다. 새 값은 비밀번호 관리자에도 넣는다.
```bash
openssl rand -hex 32 > ~/yakmeogeotgae/secrets/grafana_admin_password
yakmon up -d --no-deps --force-recreate grafana
```
확인: 옛 비밀번호로는 로그인되지 않고, 새 비밀번호로 로그인된다. 전의 로그가 그대로 보인다.

## 인증서 바꾸기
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

## 지표 스크립트 멈추기
멈춰도 마지막으로 적은 컨테이너와 맥미니의 값이 화면에 그대로 이어진다. 화면에서 빼려면 `~/yakmeogeotgae/metrics/host.prom`을 지운다. 다시 켜는 명령은 "지표 스크립트 설치하기"의 `launchctl bootstrap`이다.
```bash
launchctl bootout gui/$(id -u)/yakmeogeotgae-metrics
```
확인: "지표 스크립트 설치하기"의 `launchctl print`가 `Could not find service`를 낸다.

## 처음 띄우기
운영과 개발 서버를 먼저 띄운다. 두 서버의 Compose가 수집기가 쓰는 지표의 네트워크를 만든다. "지표 스크립트 설치하기", [access-log.md](access-log.md)의 "기록 켜기"의 1과 2, [alerts.md](alerts.md)의 "알림 켜기"의 1, 2, 4도 먼저 한다. 웹훅 주소의 파일이 없으면 수집기가 뜨지 않는다("설정을 바꿨을 때").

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

## 지표 스크립트 설치하기
스크립트가 바뀌었을 때도 이 명령으로 다시 설치한다. 배포와 수집기의 "설정을 바꿨을 때"는 스크립트를 바꾸지 않는다. [README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다.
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

## 지표 켜기
지표가 없던 때에 수집기를 띄운 맥미니에서 한 번 한다. `develop`에 지표를 더한 뒤에 한다. 운영 서버는 3에서 이미지를 바꿔 지표를 연 버전으로 다시 만든다. 개발 서버는 자동 배포가 지표를 연 버전으로 다시 만든다.

1. "지표 스크립트 설치하기"를 한다.
2. 개발 서버가 지표의 네트워크에 있는지 본다.
   ```bash
   docker inspect yakmeogeotgae-dev-server-1 --format '{{range $name, $_ := .NetworkSettings.Networks}}{{$name}} {{end}}'
   ```
   기대 결과: `yakmeogeotgae-dev_metrics`가 있다. 없으면 자동 배포가 아직 돌지 않은 것이다. [dev-server.md](dev-server.md)의 "기록 보기"로 배포를 확인하고, 5분 뒤에 다시 본다.
3. 운영의 이미지를 바꾸고 서버를 다시 만든다. 이미지와 저장소의 폴더는 같은 커밋으로 맞춘다. DB의 주소가 이미지 안에 있어, 폴더만 최신이고 이미지가 그보다 앞이면 서버가 시작하지 못하는 경우가 있다.

   먼저 [setup.md](setup.md)의 "4. 서버 이미지"로 최신 `develop`의 이미지를 맥미니에 보낸다. 그다음 맥미니에서 폴더를 받고 이미지가 있는지 본다.
   ```bash
   (umask 022 && git -C ~/yakmeogeotgae/repo pull --ff-only)
   image=yakmeogeotgae-server:$(git -C ~/yakmeogeotgae/repo rev-parse HEAD)
   docker image inspect $image --format ok
   ```
   기대 결과: `ok`가 나온다. 나오지 않으면 이미지를 만든 뒤에 `develop`이 바뀐 것이다. 이미지를 다시 보내고 여기부터 다시 한다.

   서버를 다시 만든다. 다시 만드는 동안 요청이 실패한다. [secrets.md](secrets.md)의 "모든 값에 같은 것"의 시각을 피한다.
   ```bash
   sed -i '' "s|^SERVER_IMAGE=.*|SERVER_IMAGE=$image|" ~/yakmeogeotgae/env
   yak up -d
   docker inspect yakmeogeotgae-server-1 --format '{{range $name, $_ := .NetworkSettings.Networks}}{{$name}} {{end}}'
   curl -s http://127.0.0.1:8080/actuator/health
   ```
   기대 결과: `yakmeogeotgae_metrics`가 있고 `{"status":"UP"}`이 나온다.
4. 지표 파일의 폴더를 환경 변수 파일에 적고 수집기를 다시 만든다. 다시 만드는 동안의 로그는 다시 켠 뒤에 들어온다. 먼저 "설정을 바꿨을 때"의 `stat`으로 수집기가 읽는 비밀 값 파일 넷이 있는지 본다. `discord_alert_webhook`이 없으면 [alerts.md](alerts.md)의 "알림 켜기"의 1과 2를 먼저 한다.
   ```bash
   echo "HOST_METRICS_DIR=$HOME/yakmeogeotgae/metrics" >> ~/yakmeogeotgae/env
   yakmon up -d --force-recreate
   ```
   확인: "처음 띄우기"의 확인과 같다.
