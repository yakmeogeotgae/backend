# IP 차단

맥미니의 launchd가 1분마다 `yak-block`으로 운영과 개발 서버의 접속 로그를 3분씩 보고, 아래 조건에 걸린 IP를 Cloudflare의 차단 목록 `blocked_ips`에 넣는다. 목록에 있는 IP의 요청은 운영과 개발 서버에서 모두 403을 받는다. 사람이 지울 때까지 풀리지 않는다.

차단하면 Discord의 배포·개발 채널로 차단한 수와 이유를 알린다. IP는 보내지 않는다. 웹훅은 개발 서버의 배포와 같은 파일을 쓴다([dev-server.md](dev-server.md)의 "자동 배포 켜기"의 2). 알린 IP는 접속 로그에서 걸리는 동안 `~/yakmeogeotgae/block/notified`에 있고 다시 알리지 않는다.

| 조건 | 차단하지 않는 것 |
|---|---|
| 없는 경로를 1번 부름. 예: `/.env` | `/`, `/favicon.ico`, `/robots.txt`, `/apple-touch-icon…`, `/.well-known/…`, 개발 서버의 API 문서 |
| 10초에 100번을 넘게 부름 | |
| 429를 1분에 30번 받음 | |

통신사의 IP는 여러 사람이 함께 쓰는 경우가 있다. 차단하면 같은 IP의 다른 회원도 접속하지 못한다. IPv6는 앞의 64비트(`/64`)를 IP 하나로 본다.

이 파일의 `yak`는 운영이다. 새 셸에서는 [README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다.

## 풀기
1. 다시 걸리면 안 되는 IP면 먼저 예외에 적는다("예외 IP 적기").
2. 메모의 시각에서 5분이 지난 뒤에 `blocked_ips`에서 그 IP를 지운다. 먼저 지우면 접속 로그에 남은 요청으로 다시 차단된다.

확인: 1분 뒤 그 IP에서 `https://api.<도메인>/actuator/health`를 부르면 200이 온다.

## 손으로 차단하기
`blocked_ips`에서 Add items를 누르고 IP와 이유를 적는다. IPv6는 `2001:db8:1:2::/64`처럼 앞의 네 칸과 `::/64`로 적는다.

확인: 1분 뒤 nginx의 접속 로그에 그 IP의 새 요청이 없다.
```bash
yak logs --no-log-prefix --since 1m nginx | grep -cF '"ip":"<IP>"'
```
기대 결과: `0`이 나온다.

## 차단한 IP 보기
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
| `Discord에 알리지 못했다` | 차단은 됐다. 접속 로그에 그 IP가 남아 있는 3분 동안 다음 실행이 다시 알린다. `웹훅 주소가 없다`나 `HTTP 404`가 나오면 [dev-server.md](dev-server.md)의 "웹훅 주소 바꾸기"를 한다 |

## 요청이 많은 IP 찾기
Grafana의 Explore에서 본다([monitoring.md](monitoring.md)의 "노트북에서 접속하기"). 요청이 많은 IP는 아래의 조회를 적은 뒤 Options의 Type을 Instant로 바꾸고 실행한다. 최근 1시간의 요청 수가 나온다.
```
topk(10, sum by (ip) (count_over_time({env="prod", service="nginx"} | json | ip!="" [1h])))
```
그 IP가 부른 경로는 아래로 본다.
```
{env="prod", service="nginx"} | json | ip="<IP>"
```
Cloudflare가 거절한 요청은 nginx에 오지 않는다. 그 요청은 Cloudflare의 Security > Analytics에서 본다.

## 예외 IP 적기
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

## API 키 바꾸기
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

## 차단 멈추기
이미 차단한 IP는 풀리지 않는다. 다시 켜는 명령은 "차단 켜기"의 8이다.
```bash
launchctl bootout gui/$(id -u)/yakmeogeotgae-block
```
확인: "차단 켜기"의 8에 있는 `launchctl print`가 `Could not find service`를 낸다.

## 차단 켜기
처음 한 번 한다. 메뉴의 이름이 다르면 설정의 이름으로 찾는다.

1. Cloudflare에서 차단 목록을 만든다. 계정의 Manage Account > Configurations > Lists > Create a list에서 이름은 `blocked_ips`, 종류는 IP다. 무료 요금제는 목록이 1개다. 다른 목록이 이미 있으면 멈추고 담당자에게 묻는다.
2. API 키를 만든다. My Profile > API Tokens > Create token > Start from scratch > Start with an Account policy에서 아래 값을 넣고, 키를 비밀번호 관리자에 넣는다. 키는 한 번만 보인다.

   | 항목 | 값 |
   |---|---|
   | 권한 | Account Filter Lists의 Edit. 다른 권한은 더하지 않는다 |
   | 대상 | Include, 이 계정 하나. 처음 값은 All accounts다 |
   | Token expiration, Client IP address filtering | No expiration으로 두고 IP는 비운다. IP를 제한하면 집의 IP가 바뀔 때 차단이 멈춘다 |
3. 키를 맥미니에 넣는다. [README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다. 둘째 명령에 키를 붙여 넣고 Enter와 Ctrl-D를 누른다.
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
7. 스크립트와 launchd 설정을 설치한다. 스크립트가 바뀌었을 때도 이 명령으로 다시 설치한다. 배포는 스크립트를 바꾸지 않는다. 개발 서버에 `/api/` 밖의 새 경로를 연 경우에는 `develop`에 병합하자마자 아래 명령의 `main`을 모두 `develop`으로 바꿔 설치한다. 설치하지 않으면 개발 서버에서 그 경로를 부른 IP가 운영에서도 차단된다.
   ```bash
   mkdir -p ~/.local/bin ~/Library/LaunchAgents
   git -C ~/yakmeogeotgae/repo fetch -q origin main &&
     git -C ~/yakmeogeotgae/repo show origin/main:deploy/block/block.sh > ~/.local/bin/yak-block.new &&
     chmod 700 ~/.local/bin/yak-block.new &&
     mv ~/.local/bin/yak-block.new ~/.local/bin/yak-block &&
     git -C ~/yakmeogeotgae/repo show origin/main:deploy/block/yakmeogeotgae-block.plist > ~/Library/LaunchAgents/yakmeogeotgae-block.plist
   ```
   확인:
   ```bash
   git -C ~/yakmeogeotgae/repo show origin/main:deploy/block/block.sh | cmp - ~/.local/bin/yak-block && echo same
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
