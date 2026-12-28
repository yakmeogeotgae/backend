# 정기 점검

알림이 오지 않아 깨져야 알게 되는 것을 매달 1일에 본다(담당자 결정). 점검할 날은 담당자의 캘린더에 넣은 반복 일정이 알린다.

- 아래의 다섯 절을 순서대로 한다. 결과는 따로 적지 않고, 고칠 것만 티켓으로 만든다(담당자 결정).
- 티켓에 도메인, 카드, IP를 적지 않는다.

## 만료와 결제
브라우저에서 본다. 만료일이 바뀌었으면 캘린더에 만료 30일 전의 하루짜리 일정을 넣는다.

| 볼 것 | 보는 곳 | 정상 |
|---|---|---|
| 도메인 | 도메인을 산 곳의 도메인 목록 | 자동 갱신이 켜져 있고, 만료일이 지나지 않았다 |
| Apple 개발자 멤버십 | https://developer.apple.com/account 의 Membership details | 자동 갱신이 켜져 있고, 만료일이 지나지 않았다 |
| 결제 수단 | 도메인을 산 곳, Apple 계정, Cloudflare의 Billing | 카드의 유효기간이 다음 결제일보다 뒤다. 실패한 결제가 없다 |

자동 갱신이 꺼져 있으면 켠다. 카드가 만료됐거나 결제가 실패했으면 결제 수단을 바꾸고 손으로 갱신한다.

수집기의 인증서는 10년짜리라 매달 보지 않는다. 끝나는 날은 [monitoring.md](monitoring.md)의 "인증서 바꾸기"로 본다.

## 취약점과 버전
노트북에서 최신 `develop`을 체크아웃한 저장소의 맨 위 폴더에서 실행한다.

1. 열린 Dependabot 알림을 본다. 라이브러리의 취약점만 나온다.
   ```bash
   gh api 'repos/yakmeogeotgae/backend/dependabot/alerts?state=open' --jq '.[] | "\(.security_advisory.severity) \(.dependency.package.name) 고친 버전: \(.security_vulnerability.first_patched_version.identifier // "없음") \(.html_url)"'
   ```
   기대 결과: 아무것도 나오지 않는다. 나오면 아래 표를 위에서부터 보고 처음 맞는 줄을 따른다.

   | 알림 | 할 일 |
   |---|---|
   | 그 버전이 서버에 들어가지 않거나, 서버가 그 기능을 쓰지 않음 | GitHub의 알림에서 Dismiss alert를 누르고 이유를 적는다 |
   | 고친 버전이 있음 | 버전을 올리는 티켓을 만든다 |
   | 고친 버전이 없음 | 피하는 방법을 정하는 티켓을 만든다 |
2. 저장소의 버전을 본다.
   ```bash
   grep -hE '^ +image: .+:v?[0-9]' deploy/compose.yaml deploy/monitoring/compose.yaml
   grep -hE '^ +id\(.+version|^val .+Version' build.gradle.kts
   grep -o 'gradle-[0-9.]*[0-9]' gradle/wrapper/gradle-wrapper.properties
   ```
3. 맥미니에서 도는 버전을 본다. 운영과 수집기는 `main`의 버전, 개발 서버는 `develop`의 버전으로 돈다.
   ```bash
   git -C ~/yakmeogeotgae/repo fetch -q --tags origin main
   git -C ~/yakmeogeotgae/repo tag --merged origin/main --sort=-version:refname | head -1
   for file in deploy/compose.yaml deploy/monitoring/compose.yaml; do git -C ~/yakmeogeotgae/repo show origin/main:$file; done | grep -E '^ +image: .+:v?[0-9]'
   docker ps --format '{{.Names}} {{.Image}}' | grep '^yakmeogeotgae'
   ```
   기대 결과: 아래 표와 같다. 없거나 다르면 바뀐 버전이나 설정을 맥미니에 반영하지 않은 것이다.

   | 컨테이너 | 같아야 하는 것 | 다르면 |
   |---|---|---|
   | `yakmeogeotgae-server-1` | 둘째 명령의 버전. 되돌린 뒤에는 그 앞의 버전이다 | [prod-deploy.md](prod-deploy.md)의 "기록 보기" |
   | 운영의 나머지 | 셋째 명령의 이미지 | [prod-deploy.md](prod-deploy.md)의 "기록 보기" |
   | 수집기(`yakmeogeotgae-monitoring-…`) | 셋째 명령의 이미지 | [monitoring.md](monitoring.md)의 "설정을 바꿨을 때" |
   | 개발 서버(`yakmeogeotgae-dev-…`) | 2의 이미지. 서버의 이미지는 커밋 SHA라 비교하지 않는다 | [dev-server.md](dev-server.md)의 "기록 보기" |
4. 최근에 나온 버전을 본다.
   ```bash
   for repo in spring-projects/spring-boot springdoc/springdoc-openapi jwtk/jjwt firebase/firebase-admin-java google/guava \
     spring-gradle-plugins/dependency-management-plugin diffplug/spotless TNG/ArchUnit gradle/gradle \
     cloudflare/cloudflared grafana/loki prometheus/prometheus grafana/alloy grafana/grafana; do
     echo "$repo: $(gh release list -R $repo --exclude-pre-releases --limit 8 --json tagName --jq '[.[].tagName] | join(" ")')"
   done
   curl -s https://www.postgresql.org/versions.json | jq -r '"postgres: " + ([.[] | select(.supported) | "\(.major).\(.latestMinor)"] | join(" "))'
   curl -s 'https://hub.docker.com/v2/repositories/nginxinc/nginx-unprivileged/tags?name=alpine-slim&page_size=100' | jq -r '"nginx-unprivileged: " + ([.results[].name | select(test("^[0-9]+[.][0-9]+[.][0-9]+-alpine-slim$"))][:8] | join(" "))'
   ```
   기대 결과: 마지막 숫자만 다른 더 높은 버전이 없다. 예: `13.4.0`을 쓰는데 `v13.4.1`이 나오면 올리는 티켓을 만든다. Grafana의 `v13.0.1+security-01`처럼 쓰는 버전에 `security`가 붙은 것도 올린다. `diffplug/spotless`는 `gradle/`로 시작하는 것을 본다. 앞의 숫자가 다른 버전으로 올릴지는 담당자가 정한다.
5. 맥미니에서 운영과 개발 서버의 이미지에 빠진 보안 수정이 있는지 본다.
   ```bash
   for server in server dev-server; do
     image=$(docker inspect yakmeogeotgae-$server-1 --format '{{.Config.Image}}')
     echo "$image"
     docker run --rm -u 0 --entrypoint sh "$image" -c 'java -version 2>&1 | sed -n 2p; apt-get update -qq -o APT::Update::Error-Mode=any && echo "빠진 수정: $(apt-get -s upgrade | grep -c "^Inst")"'
   done
   curl -s 'https://hub.docker.com/v2/repositories/bellsoft/liberica-openjre-debian/tags?name=25.&page_size=100' | jq -r '.results[].name | select(test("^25[0-9.]*-[0-9]+$"))' | sort -V | tail -1
   ```
   기대 결과: 두 이미지에 모두 `빠진 수정: 0`이 나온다. 마지막 줄은 Java 25의 가장 높은 버전이고 이미지의 Java와 같다. Java의 `25.0.5.1+5`와 마지막 줄의 `25.0.5.1-5`는 같은 버전이다. `빠진 수정`이 없고 `E:`로 시작하는 줄이 나오면 Debian의 저장소에 접속하지 못한 것이라 다시 실행한다.

   `빠진 수정`이 1 이상이거나 Java가 마지막 줄보다 낮으면 빠진 것이 있는 이미지다.

   | 운영의 이미지 | 개발 서버의 이미지 | 할 일 |
   |---|---|---|
   | 빠진 것이 없음 | 보지 않음 | 없음 |
   | 빠진 것이 있음 | 빠진 것이 없음 | 새로 만들지 않고 [prod-deploy.md](prod-deploy.md)의 "내보내기"를 한다 |
   | 빠진 것이 있음 | 빠진 것이 있음 | 티켓을 만들어 `Dockerfile`의 "이미지만 새로 만든 날"을 바꾸는 PR을 `develop`에 병합한다. 개발 서버가 새 이미지로 바뀌면 위의 명령을 다시 실행해 빠진 것이 없는지 보고, [prod-deploy.md](prod-deploy.md)의 "내보내기"를 한다 |

## 백업
[backup.md](backup.md)의 "백업 켜기"의 10을 어제의 백업 하나로 한다. 받은 파일은 확인한 뒤 지운다.

기대 결과: `PGDMP`가 나온다.

## 운영자의 접속 기록
[access-log.md](access-log.md)의 "매달 점검하기"를 한다.

기대 결과: 모르는 IP와 프로그램이 없고, 기록을 끈 명령이 없다.

## 알림과 차단
1. [alerts.md](alerts.md)의 "시험하기"의 첫 명령을 실행한다.

   기대 결과: 2분 안에 운영 장애 채널에 "🚨 서버의 오류"가 온다. 오지 않으면 [alerts.md](alerts.md)의 "알림 켜기"의 2와 5에 있는 확인을 한다.
2. UptimeRobot에서 모니터를 본다.

   기대 결과: 모니터가 `Up`이고 마지막으로 확인한 시각이 10분 안이다. 멈춰 있으면(Paused) 켠다. 모니터가 없으면 [alerts.md](alerts.md)의 "UptimeRobot"을 한다.
3. 맥미니에서 IP 차단이 도는지 본다.
   ```bash
   launchctl print gui/$(id -u)/yakmeogeotgae-block | grep -E 'runs =|last exit code'
   ```
   기대 결과: `last exit code = 0`이고, 1분 뒤에 다시 실행하면 `runs`가 늘어 있다. `Could not find service`가 나오면 [block.md](block.md)의 "차단 켜기"의 8을 한다.
4. Cloudflare의 `blocked_ips`와 맥미니의 차단 기록을 본다([block.md](block.md)의 "차단한 IP 보기").

   기대 결과: 목록의 IP가 10,000개보다 적고, 기록에 `차단했다` 말고 다른 줄이 없다. 다른 줄은 같은 절의 표를 따른다. 목록의 IP마다 메모의 조건을 보고 [dev-server.md](dev-server.md)의 "알림을 받았을 때"의 "IP를 자동으로 차단했습니다"를 따른다.
