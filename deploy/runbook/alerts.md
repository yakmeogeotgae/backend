# 장애 알림

Grafana가 1분마다 알림 규칙으로 장애를 찾아 Discord로 알린다. 운영과 맥미니의 장애는 운영 장애 채널로, 개발 서버의 장애는 개발 장애 채널로 온다. 맥미니의 전기나 인터넷이 끊긴 것은 밖의 UptimeRobot이 5분마다 `https://api.<도메인>/actuator/health`를 불러 찾고, 운영 장애 채널로 알린다. 운영의 배포가 실패한 것도 운영 장애 채널로 온다([prod-deploy.md](prod-deploy.md)의 "알림을 받았을 때"). 운영의 배포 성공은 운영 알림 채널로, 개발 서버의 배포 결과와 IP의 자동 차단은 배포·개발 채널로 온다([dev-server.md](dev-server.md)의 "알림을 받았을 때").

- 개발 장애 채널의 알림은 이름 앞에 `[개발]`이 붙는다. 서버와 컨테이너를 보는 규칙 아홉은 운영과 개발 서버에 같은 기준으로 적용한다. "로그 수집이 멈춤"은 운영만 봐서, 개발 서버의 로그만 끊기면 모른다.
- 끝나지 않은 장애는 4시간마다 다시 온다. 끝나면 "✅ 해결"이 온다. "서버가 다시 시작함", "서버의 오류", "푸시 실패", "소셜 로그인이 실패함", "알림 규칙을 확인하지 못함"은 해결을 알리지 않는다.
- 알림에는 제목, 무슨 일인지, 시작한 시각(한국 시간), 할 일이 있다. "서버의 오류"에는 오류가 난 클래스의 이름과 건수가, "소셜 로그인이 실패함"에는 카카오인지 Apple인지와 건수가 있다. 로그의 메시지는 없다.
- 로그와 화면은 Grafana에서 본다. 알림 아래의 "Grafana 열기"도 노트북에서 SSH를 연 뒤에만 열린다([monitoring.md](monitoring.md)의 "노트북에서 접속하기").
- 규칙, 보낼 곳, 메시지는 `deploy/monitoring/grafana/alerting/`에 있다. Grafana의 화면에서 고친 것은 Grafana를 다시 만들면 사라진다.
- Grafana를 다시 만들면 끝나지 않은 장애를 다시 알린다. 다시 만든 뒤 1분이 지나야 알림을 보낸다.
- Grafana가 멈추면 맥미니 안의 장애는 알림이 오지 않는다. 운영 서버가 멈춘 것은 UptimeRobot이 알린다.
- 배포나 점검으로 서버를 2분 넘게 멈추면 "서버가 답하지 않음"이 온다. 서버를 다시 만들거나 켤 때마다 "서버가 다시 시작함"이 온다. 개발 서버에 배포할 때마다 배포·개발 채널의 배포 알림과 함께 온다.
- 수집기가 멈추면 개발 장애 채널에도 "서버가 답하지 않음"이 오는 경우가 있다.
- 서버가 멈추면 걸려 있던 스케줄 작업의 알림("복용 알림의 확인이 멈춤", "처방의 종료가 멈춤", "오늘의 복용이 생기지 않음")은 해결로 온다. 서버가 켜진 뒤에도 끝나지 않았으면 다시 온다.

이 파일의 `yak`는 운영, `yakdev`는 개발 서버, `yakmon`은 수집기다. 새 셸에서는 [README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다.

## 알림마다 할 일
알림의 제목이 아래의 이름이다. 로그와 화면은 [monitoring.md](monitoring.md)의 "노트북에서 접속하기"로 Grafana를 열어 본다. 서버를 다시 만들 때는 [secrets.md](secrets.md)의 "모든 값에 같은 것"의 시각을 피한다.

표의 명령과 조회는 운영의 것이다. `[개발]`이 붙은 알림이면 표와 표가 가리키는 절을 아래처럼 바꿔 읽는다. `yakdev stop`으로 멈춘 개발 서버의 "서버가 답하지 않음"이면 할 일은 없다.

| 운영 | 개발 서버 |
|---|---|
| `yak` | `yakdev` |
| `http://127.0.0.1:8080` | `http://127.0.0.1:8081` |
| `yakmeogeotgae-server-1` | `yakmeogeotgae-dev-server-1` |
| `env="prod"` | `env="dev"` |
| 화면 `서버`의 운영 | 화면 `서버`의 개발 서버 |
| [secrets.md](secrets.md)의 "firebase_credentials" | [dev-server.md](dev-server.md)의 "firebase_credentials" |

| 알림 | 뜻 | 할 일 |
|---|---|---|
| 서버가 답하지 않음 | 수집기가 서버의 지표를 2분 동안 읽지 못했다 | `yak ps -a`와 `curl -s http://127.0.0.1:8080/actuator/health`를 본다. 서버가 `Up`이 아니면 `yak logs --tail 50 server db`로 원인을 보고 `yak up -d`로 켠다. `{"status":"UP"}`이 나오면 수집기가 멈춘 것이다([monitoring.md](monitoring.md)의 "지표가 들어오지 않을 때"). 수집을 되살린 뒤 멈춘 동안의 `ERROR`를 [monitoring.md](monitoring.md)의 "추적 id로 찾기"의 첫 조회로 본다. 5분 넘게 늦게 들어온 `ERROR`는 알리지 않는다 |
| 서버가 다시 시작함 | 서버가 켜졌다. 배포로 켜진 것과 스스로 죽었다가 켜진 것을 가르지 않는다. 켜진 뒤 5분 안에 다시 켜지면 따로 알리지 않는 경우가 있다 | 배포했거나 서버를 다시 만든 때면 없다. 아니면 `docker inspect yakmeogeotgae-server-1 --format '{{.RestartCount}} {{.State.StartedAt}}'`로 스스로 다시 켜진 횟수와 마지막으로 켜진 시각(UTC)을 본다. Grafana에서 `{env="prod", service="server"}`를 조회해 켜지기 바로 전의 로그를 보고, 화면 `서버`에서 그때의 메모리를 본다 |
| 서버의 오류 | 서버가 `ERROR` 로그를 남겼다. API의 500, DB를 기다리다 실패한 503, 스케줄 작업의 예외가 여기에 든다. 알림에 오류가 난 클래스와 그때까지 5분 동안의 건수가 있다 | Grafana에서 [monitoring.md](monitoring.md)의 "추적 id로 찾기"의 첫 조회로 오류를 본다. 같은 클래스의 오류는 5분 안에 다시 나면 따로 알리지 않고, 다른 클래스에서 나면 다시 온다 |
| 푸시 실패 | 푸시를 보내지 못했거나, 대기가 가득 차 알림 작업을 버렸다. 등록이 해제된 기기뿐인 실패는 알리지 않는다 | Grafana에서 `{env="prod", service="server"} \|~ "알림 발송 실패\|알림 작업 버림"`을 조회한다. `failures`에 오류 코드와 건수가 있다. 코드마다 할 일은 "푸시의 오류 코드"에 있다 |
| 소셜 로그인이 실패함 | 카카오나 Apple 한 곳에서 로그인과 가입이 10분 안에 3건 실패했다. 그곳이 3초 안에 답하지 않거나, 연결하지 못하거나, 오류로 답했다. 토큰이 틀린 로그인은 세지 않는다 | Grafana에서 `{env="prod", service="server"} \|= "code=AUTH_PROVIDER_UNAVAILABLE"`을 조회한다. 스택 트레이스의 `Caused by`에 원인이 있다. 카카오와 Apple이 함께 실패하면 맥미니의 인터넷을 본다. 한 곳만 실패하면 그 회사가 알린 장애가 있는지 본다. 그곳이 되살아나면 할 일은 없다 |
| 로그 수집이 멈춤 | 운영 nginx의 접속 로그가 15분 동안 Loki에 들어오지 않았다. 로그 수집이 멈췄거나, 터널이나 nginx가 멈춰 요청이 오지 않거나, UptimeRobot이 부르지 않는 것이다. 로그 수집이 멈춘 동안 두 서버의 "서버의 오류", "푸시 실패", "소셜 로그인이 실패함"을 알리지 못한다 | `yak logs --no-log-prefix --since 15m nginx`를 본다. 접속 로그가 있으면 [monitoring.md](monitoring.md)의 "로그가 들어오지 않을 때"를 본다. 되살린 뒤 멈춘 동안의 `ERROR`를 [monitoring.md](monitoring.md)의 "추적 id로 찾기"의 첫 조회로 본다. 접속 로그가 없으면 `yak ps -a`와 `yak logs --tail 20 tunnel nginx`를 본다. 둘 다 정상이면 UptimeRobot의 모니터가 켜져 있는지 본다 |
| 알림 규칙을 확인하지 못함 | Grafana가 Loki를 조회하지 못했다. 그동안 두 서버의 "서버의 오류", "푸시 실패", "소셜 로그인이 실패함"과 운영의 "로그 수집이 멈춤"을 알리지 못한다 | [monitoring.md](monitoring.md)의 "로그가 들어오지 않을 때"를 본다. 되살린 뒤 멈춘 동안의 `ERROR`를 [monitoring.md](monitoring.md)의 "추적 id로 찾기"의 첫 조회로 본다. 5분 넘게 늦게 들어온 `ERROR`는 알리지 않는다 |
| 맥미니의 메모리가 모자람 | 맥미니의 메모리를 5분 동안 80% 넘게 썼다 | 화면 `서버`의 맥미니 칸에서 언제부터 늘었는지 본다. `docker stats --no-stream`으로 많이 쓰는 컨테이너를 본다 |
| 맥미니의 CPU가 모자람 | 맥미니의 CPU를 5분 동안 80% 넘게 썼다 | "맥미니의 메모리가 모자람"과 같다 |
| 컨테이너의 메모리가 모자람 | 알림에 적힌 컨테이너가 메모리를 5분 동안 상한의 80% 넘게 썼다. 상한이 없으면 Docker 가상 머신의 메모리와 비교한다 | 화면 `서버`의 컨테이너 칸에서 언제부터 늘었는지 본다 |
| 맥미니의 디스크가 모자람 | 맥미니의 디스크를 85% 넘게 썼다 | `df -h /System/Volumes/Data`와 `docker system df`로 쓴 곳을 본다. [README](../README.md)의 "하면 안 되는 것"의 명령으로 비우지 않는다 |
| 지표 스크립트가 멈춤 | `yak-metrics`가 5분 동안 지표 파일을 고치지 않았다. 그동안 맥미니와 컨테이너의 알림은 마지막 값만 본다 | [monitoring.md](monitoring.md)의 "지표가 들어오지 않을 때"의 `launchctl print`와 기록을 본다 |
| 복용 알림의 확인이 멈춤 | 1분마다 도는 복용 알림의 확인이 5분 동안 성공하지 않았다. 그동안 예정 시각과 놓침의 알림이 가지 않는다. 확인이 다시 성공하면 그때부터 5분 전 것까지 간다 | "서버의 오류"가 함께 왔으면 그 오류를 본다. 오류가 없으면 작업이 돌지 않는 것이라 서버를 다시 만든다(`yak up -d --no-deps --force-recreate server`). 다시 만들면 그때까지 가지 않은 알림은 가지 않는다 |
| 처방의 종료가 멈춤 | 1시간마다 도는 기간이 지난 처방의 종료가 2시간 동안 성공하지 않았다 | "복용 알림의 확인이 멈춤"과 같다 |
| 오늘의 복용이 생기지 않음 | 0시 0분 10초에 도는 오늘의 복용 생성이 0시 5분까지 성공하지 않았다. 그날의 복용이 없다 | "서버의 오류"가 함께 왔으면 그 오류를 먼저 고친다. 0시 10분 뒤에 서버를 다시 만든다. 서버는 켜질 때 오늘의 복용을 만든다. 다시 만들면 켜질 때의 생성이 실패해도 해결의 알림이 온다. `yak logs --since 5m server \| grep DoseScheduler`에 `오늘의 복용 생성`이 나오는지 본다 |
| 백업이 멈춤 | 운영 DB의 백업이 2시간 동안 성공하지 않았거나, 성공한 시각의 지표가 없다 | [backup.md](backup.md)의 "기록 보기"를 본다 |
| UptimeRobot의 Down | 밖에서 부른 `https://api.<도메인>/actuator/health`의 응답에 `"status":"UP"`이 없다 | 채널에 Grafana의 알림도 왔으면 그 알림의 할 일을 한다. 오지 않았으면 맥미니의 전기나 인터넷이 끊긴 것이다. 맥미니에 닿으면 `yak ps -a`와 `yak logs --tail 20 tunnel nginx`를 본다 |

### 푸시의 오류 코드
FCM이 오류 코드를 주지 않은 실패에는 Firebase SDK가 붙인 코드가 로그에 남는다. 표에는 둘을 함께 적는다.

| 오류 코드 | 뜻 | 할 일 |
|---|---|---|
| `UNREGISTERED` | 앱을 지웠거나 기기 토큰이 만료됐다 | 없다. 서버가 등록을 지웠다 |
| `INVALID_ARGUMENT` | 기기 토큰의 형식이나 알림의 내용이 틀렸다 | 한 가족에서만 나면 앱이 FCM에서 받은 토큰을 그대로 등록하는지 본다. 여러 가족에서 나면 최근 배포가 알림의 내용을 바꿨는지 본다 |
| `SENDER_ID_MISMATCH` | 앱과 서버가 다른 Firebase 프로젝트를 쓴다 | 앱의 Firebase 설정과 `firebase_credentials`의 `project_id`가 같은지 본다 |
| `THIRD_PARTY_AUTH_ERROR` | Firebase에 등록한 APNs 인증 키가 틀렸거나 없다. iOS의 기기만 실패한다 | Firebase 콘솔에서 APNs 인증 키를 확인한다 |
| `QUOTA_EXCEEDED` | FCM의 발송 한도를 넘었다 | Grafana에서 `{env="prod", service="server"} \|= "[NotificationSender]"`를 조회해 어느 가족에 몰렸는지 본다 |
| `UNAVAILABLE`, `INTERNAL`, `DEADLINE_EXCEEDED` | FCM이 처리하지 못했거나, FCM에 연결하지 못했거나, 제한 시간 안에 답하지 않았다 | Firebase의 상태 페이지를 본다. 장애가 없으면 맥미니의 인터넷을 본다. 실패한 알림은 다시 보내지 않는다 |
| `UNAUTHENTICATED`, `PERMISSION_DENIED` | FCM이 서버의 서비스 계정을 거절했다 | Google Cloud에서 서비스 계정의 권한과 FCM API의 사용 설정을 본다 |
| `UNKNOWN` | FCM과의 연결이 끊겼거나, 서비스 계정의 키로 접속 토큰을 받지 못했다 | 모든 푸시가 실패하면 Google Cloud에서 서비스 계정의 키가 있는지 본다. 없으면 [secrets.md](secrets.md)의 "firebase_credentials"의 순서로 키를 바꾼다 |

## 시험하기
운영 서버의 로그에 `ERROR` 한 줄을 적는다. 회원의 요청은 바뀌지 않는다.
```bash
docker exec yakmeogeotgae-server-1 sh -c 'echo "$(date "+%Y-%m-%d %H:%M:%S.000") [ERROR] [SYSTEM] [runbook] runbook.AlertTest - 장애 알림 시험" > /proc/1/fd/1'
```
기대 결과: 2분 안에 운영 장애 채널에 "🚨 서버의 오류"가 오고, `AlertTest`에서 `ERROR` 로그 1건이라고 적혀 있다. 해결은 오지 않는다.

개발 서버의 알림은 개발 서버의 로그에 적어 본다.
```bash
docker exec yakmeogeotgae-dev-server-1 sh -c 'echo "$(date "+%Y-%m-%d %H:%M:%S.000") [ERROR] [SYSTEM] [runbook] runbook.AlertTest - 장애 알림 시험" > /proc/1/fd/1'
```
기대 결과: 2분 안에 개발 장애 채널에 "🚨 [개발] 서버의 오류"가 온다. 운영 장애 채널에는 오지 않는다.

서버가 실제로 멈춘 때의 알림과 해결은 개발 서버를 멈춰 본다. 밤 11시 50분부터 0시 10분까지는 하지 않는다.
```bash
yakdev stop server
```
기대 결과: 4분 안에 개발 장애 채널에 "🚨 [개발] 서버가 답하지 않음"이 온다.
```bash
yakdev up -d
```
기대 결과: 7분 안에 "🚨 [개발] 서버가 다시 시작함"과 "✅ 해결: [개발] 서버가 답하지 않음"이 온다.

맥미니의 알림과 해결은 지표 스크립트를 멈췄다 켜서 본다. 멈춘 동안 화면 `서버`의 컨테이너와 맥미니의 값이 멈춘다.
```bash
launchctl bootout gui/$(id -u)/yakmeogeotgae-metrics
```
기대 결과: 8분 안에 "🚨 지표 스크립트가 멈춤"이 온다.
```bash
launchctl bootstrap gui/$(id -u) ~/Library/LaunchAgents/yakmeogeotgae-metrics.plist
```
기대 결과: 10분 안에 "✅ 해결: 지표 스크립트가 멈춤"이 온다. 해결은 묶음을 다시 보는 5분마다 보낸다.

## 웹훅 주소 바꾸기
주소를 아는 사람은 그 채널에 글을 쓴다. 유출되면 Discord에서 옛 웹훅을 먼저 지운다. 새 웹훅의 주소를 비밀번호 관리자에 넣고, "알림 켜기"의 2에서 그 채널의 파일을 바꾼 뒤 Grafana를 다시 만든다. 운영 장애 채널이면 UptimeRobot과 GitHub의 `DISCORD_ALERT_WEBHOOK_URL`([prod-deploy.md](prod-deploy.md)의 "자동 배포 켜기"의 1)에 넣은 주소도 바꾼다. 운영의 배포는 맥미니의 파일을 읽어 따로 바꿀 것이 없다.
```bash
yakmon up -d --no-deps --force-recreate grafana
```
확인: 1분 뒤에 "시험하기"에서 그 채널로 보내는 `ERROR`의 명령을 실행한다.

## 알림 켜기
처음 한 번 한다. [README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다.

1. Discord의 운영 장애 채널과 개발 장애 채널에서 웹훅을 하나씩 만들고, 주소를 비밀번호 관리자에 넣는다. 운영 알림 채널이나 배포·개발 채널의 웹훅과 다른 것이다.
2. 맥미니에 넣는다. 첫 명령에 운영 장애 채널의 주소를, 둘째 명령에 개발 장애 채널의 주소를 붙여 넣고 Enter와 Ctrl-D를 누른다.
   ```bash
   cat > ~/yakmeogeotgae/secrets/discord_alert_webhook
   ```
   ```bash
   cat > ~/yakmeogeotgae/secrets/discord_dev_alert_webhook
   ```
   확인:
   ```bash
   stat -f '%Lp %N' ~/yakmeogeotgae/secrets/discord_{alert,dev_alert}_webhook
   for name in discord_alert_webhook discord_dev_alert_webhook; do
     sed 's/.*/url = "&"/' ~/yakmeogeotgae/secrets/$name | curl -s -o /dev/null -w '%{http_code}\n' -K - -H 'Content-Type: application/json' -d "{\"content\":\"알림 시험: $name\"}"
   done
   ```
   기대 결과: 두 파일은 600이다. `204`가 두 번 나온다. 운영 장애 채널에 "알림 시험: discord_alert_webhook"이, 개발 장애 채널에 "알림 시험: discord_dev_alert_webhook"이 온다.
3. 백업 스크립트를 다시 설치하고 손으로 한 번 백업한다([backup.md](backup.md)의 "백업 켜기"의 7과 8). 다시 설치한 스크립트가 성공한 시각을 지표로 적는다. 이 지표가 없으면 "백업이 멈춤"이 온다.

   확인:
   ```bash
   cat ~/yakmeogeotgae/metrics/backup.prom
   ```
   기대 결과: `yak_backup_last_success_timestamp_seconds`와 방금의 시각(초)이 한 줄 나온다.
4. "UptimeRobot"을 한다. 부르는 것이 없는 채로 규칙을 켜면 "로그 수집이 멈춤"이 온다.
5. 2부터 4까지 마친 뒤에 수집기를 다시 만든다([monitoring.md](monitoring.md)의 "설정을 바꿨을 때").

   확인 (1분 뒤):
   ```bash
   printf 'user = "admin:%s"\n' "$(cat ~/yakmeogeotgae/secrets/grafana_admin_password)" | curl -s -K - http://127.0.0.1:8082/api/prometheus/grafana/api/v1/rules | jq -r '.data.groups[].rules[] | "\(.state) \(.health) \(.name)"'
   ```
   기대 결과: 규칙 열다섯이 `inactive ok`로 시작한다. `pending`이나 `firing`인 규칙은 지금 걸린 장애다. `error`인 규칙은 조회에 실패한 것이라 [monitoring.md](monitoring.md)의 "로그가 들어오지 않을 때"와 "지표가 들어오지 않을 때"를 본다.
6. "시험하기"를 한다.

## UptimeRobot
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
