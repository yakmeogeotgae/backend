# 운영의 배포

`develop`에서 `main`으로 보낸 PR을 병합하면 GitHub Actions(`.github/workflows/cd-prod.yml`)가 개발 서버에서 확인한 이미지에 PR의 제목에 있는 버전을 붙인다. 맥미니의 launchd가 1분마다 `yak-deploy --auto`로 새 버전을 찾아, DB를 백업하고 배포한다. 새 버전이 90초 안에 `UP`이 되지 않으면 이전 버전으로 되돌린다. 성공은 Discord의 운영 알림 채널로, 실패는 운영 장애 채널로 온다.

자동 배포는 밤 11시 50분부터 0시 10분까지, 서버 컨테이너를 멈췄을 때는 배포하지 않는다. 배포했거나 되돌린 적이 있는 버전도 다시 배포하지 않는다.

| 명령 | 하는 일 |
|---|---|
| `yak-deploy <버전>` | 그 버전을 배포한다. 이전 버전을 적으면 되돌린다. 예: `yak-deploy v1.0.0` |
| `yak-deploy --auto` | launchd가 쓴다. 사람은 1분을 기다리지 않을 때만 쓴다 |

배포는 운영의 저장소 폴더(`~/yakmeogeotgae/repo`)도 그 버전으로 바꾼다. 이 폴더에서 `git pull`이나 `git switch`를 하지 않는다. 떠 있는 버전과 설정이 달라진다.

이 파일의 `yak`는 운영이다. 새 셸에서는 [README](../README.md)의 "셸을 열 때마다"를 먼저 실행한다.

## 내보내기
1. 개발 서버가 `develop`의 마지막 버전인지 보고, 그 버전에서 바뀐 기능을 확인한다.
   ```bash
   docker inspect yakmeogeotgae-dev-server-1 --format '{{.Config.Image}} {{.State.Status}}'
   ```
   기대 결과: 태그가 저장소의 Actions > CD (dev)에서 마지막으로 성공한 실행의 커밋이고 `running`이다. 다르면 [dev-server.md](dev-server.md)의 "기록 보기"를 본다.
2. `develop`에서 `main`으로 PR을 만든다. 제목은 `chore: v1.0.0 운영 배포`의 모양이다. 버전을 올리는 방법은 `docs/project.md`의 "Git"에 있다.
3. 새벽에 Merge commit으로 병합한다(담당자 결정). 병합하는 시각이 배포하는 시각이다. 서버를 바꾸는 동안 요청이 실패하고, 그 사이가 예정 시각인 미복용 알림은 가지 않는다.
4. 5분 뒤에 확인한다.
   ```bash
   docker inspect yakmeogeotgae-server-1 --format '{{.Config.Image}} {{.State.Status}}'
   grep '^SERVER_IMAGE=' ~/yakmeogeotgae/env
   git -C ~/yakmeogeotgae/repo describe --tags
   curl -s http://127.0.0.1:8080/actuator/health
   docker ps --format '{{.Names}} {{.Status}}'
   ```
   기대 결과: 운영 알림 채널에 "✅ 운영 서버에 배포했습니다"가 온다. 두 이미지의 태그와 셋째 명령의 값이 그 버전이고 `{"status":"UP"}`이 나온다. 개발 서버와 다른 서비스의 컨테이너는 `Up` 시간이 배포 전부터다. 운영 장애 채널에는 "서버가 다시 시작함"이 온다.
5. 배포가 반영하지 않는 파일이 바뀌었는지 본다.
   ```bash
   git -C ~/yakmeogeotgae/repo diff --stat <이전 버전> <버전> -- deploy/monitoring deploy/access-log deploy/block deploy/backup deploy/deploy.sh deploy/yakmeogeotgae-deploy.plist
   ```
   기대 결과: 아무것도 나오지 않는다. 나온 파일은 [README](../README.md)의 "상황마다 볼 파일"의 둘째 표대로 반영한다.

## 알림을 받았을 때
| 알림 | 할 일 |
|---|---|
| 운영 서버에 배포했습니다 | "내보내기"의 5를 한다 |
| 운영 서버의 배포에 실패해 되돌렸습니다 | 운영은 이전 버전으로 돈다. "기록 보기"의 기록에서 `뜨지 않았다` 아래에 그 버전의 서버와, 설정이 바뀐 nginx나 DB의 마지막 로그가 50줄씩 있다. 원인을 고친 PR을 `develop`에 병합하고 더 높은 버전으로 내보낸다. 코드가 아니라 맥미니의 문제였으면 "손으로 배포하기"로 같은 버전을 다시 배포한다 |
| 운영 서버가 멈춰 있습니다 | "두 버전이 모두 뜨지 않을 때"를 한다 |
| 이미지를 받지 못했습니다 | 같은 버전으로는 한 번만 온다. 자동 배포가 1분마다 다시 받는다. 기록의 오류와 패키지가 공개인지([dev-server.md](dev-server.md)의 "자동 배포 켜기"의 3) 본다 |
| DB를 백업하지 못했습니다 | 같은 버전으로는 한 번만 온다. 자동 배포가 1분마다 다시 백업하고, 백업하면 배포한다. 배포 기록의 `백업하지 못했다`에 이유가 있다. 할 일은 [backup.md](backup.md)의 "기록 보기"의 첫 표에 있다 |
| 운영에 내보낼 버전을 만들지 못했습니다 | 알림의 주소에서 실패한 단계를 보고 아래 표를 따른다 |

| 실패한 단계 | 할 일 |
|---|---|
| Read version from PR title | PR의 제목을 고치고 Re-run failed jobs를 누른다. 버전은 `main`의 마지막 버전보다 높아야 한다 |
| Find image checked on dev server | 오류에 적힌 커밋의 CD (dev) 실행을 본다. 돌고 있거나 GitHub의 문제로 실패했으면, 성공한 뒤 개발 서버에서 확인하고 Re-run failed jobs를 누른다. 코드를 고쳐야 하면 고친 PR을 `develop`에 병합하고 `main`으로 PR을 새로 만든다 |
| 그 밖 | Re-run failed jobs를 누른다 |

## 손으로 배포하기
밤 11시 50분부터 0시 10분까지는 하지 않는다([secrets.md](secrets.md)의 "모든 값에 같은 것"). 손으로 하는 배포는 시각을 보지 않는다. 시작한 배포는 Ctrl-C로 멈추지 않고, 확인과 되돌리기까지 마친다.
```bash
git -C ~/yakmeogeotgae/repo fetch -q --tags origin main
git -C ~/yakmeogeotgae/repo tag --merged origin/main --sort=-version:refname | head -5
```
기대 결과: `main`의 마지막 버전 다섯이 높은 것부터 나온다.
```bash
yak-deploy <버전>
```
확인: `배포했다: <버전>`이 나온다. 나머지는 "내보내기"의 4와 같다.

## 되돌리기
새 버전이 떴지만 기능에 문제가 있는 경우의 순서다. 이전 버전을 손으로 배포한다. 새 버전이 적용한 마이그레이션은 되돌아가지 않고, 백업하지 않는다. 이전 버전이 뜨지 않으면 스크립트가 되돌리기 전의 버전으로 돌아간다.
```bash
yak-deploy <이전 버전>
```
확인: "손으로 배포하기"와 같다. 2분 뒤에도 `docker inspect`의 태그가 그대로다.

자동 배포는 되돌린 버전을 다시 바꾸지 않는다. 고친 버전을 더 높은 버전으로 내보내면 그 버전을 배포한다. 데이터가 망가졌으면 [backup.md](backup.md)의 "되살리기"를 한다.

## 두 버전이 모두 뜨지 않을 때
운영이 멈춰 있다. 저장소 폴더와 `SERVER_IMAGE`는 이전 버전의 것으로 돌아와 있다.

1. 원인을 본다.
   ```bash
   yak ps -a
   yak logs --tail 50 server db
   df -h ~
   ```

   | 원인 | 할 일 |
   |---|---|
   | 서버의 로그에 Flyway나 스키마 검증(`Schema validation`)의 오류가 있음 | 새 버전의 마이그레이션이 바꾼 DB에서 이전 버전이 뜨지 않는 것이다. 2부터 한다 |
   | 디스크에 빈 곳이 없거나, 비밀 값 파일이 없거나, Docker가 답하지 않음 | 원인을 고치고 `yak up -d`로 켠다. 2부터는 하지 않는다 |
   | `db`가 계속 `Restarting` | [backup.md](backup.md)의 "DB가 뜨지 않을 때 되살리기"를 한다. 고를 백업은 2의 것이다 |
2. 배포 직전의 백업을 찾는다. 그 뒤에 저장한 기록만 잃는다.
   ```bash
   grep -A 1 '백업한다: <실패한 버전>$' ~/Library/Logs/yakmeogeotgae-deploy.log | tail -1
   ```
   기대 결과: `백업했다: <이름>`이 나온다.
3. [backup.md](backup.md)의 "되살리기"를 처음부터 한다. 2에서 고를 백업은 위의 이름이다. 버전은 바꾸지 않는다. 6의 `yak up -d`가 이전 버전을 켠다.

   확인: "내보내기"의 4에 있는 명령에서 이전 버전과 `{"status":"UP"}`이 나온다.
4. 고친 버전을 더 높은 버전으로 내보낸다. 자동 배포는 실패한 버전을 다시 배포하지 않는다.

## 기록 보기
```bash
tail -50 ~/Library/Logs/yakmeogeotgae-deploy.log
cat ~/yakmeogeotgae/deploy/started
```
기대 결과: 배포마다 `백업한다`, `배포한다`, `배포했다` 또는 `되돌렸다`가 있다. 이전 버전을 손으로 배포한 때에는 `백업한다`가 없다. 할 일이 없는 확인은 기록하지 않는다. `started`는 배포를 시작했거나 떠 있던 버전의 목록이고, 자동 배포는 그 버전을 다시 배포하지 않는다.

병합했는데 10분이 지나도 알림이 없으면 아래를 차례로 본다.

| 볼 것 | 뜻 |
|---|---|
| 저장소의 Actions > CD (prod) | 실패했으면 "알림을 받았을 때"의 둘째 표를 따른다. 알림이 오지 않은 것은 GitHub의 `DISCORD_ALERT_WEBHOOK_URL`이 없거나 틀린 것이다 |
| 기록의 `GitHub에서 마지막 버전을 읽지 못했다` | 1분마다 다시 읽는다. 계속 나오면 맥미니의 인터넷과 GitHub의 상태를 본다 |
| 기록의 `다른 백업이 돌고 있어 배포하지 않았다` | 1분 뒤에 다시 한다. 계속 나오면 [backup.md](backup.md)의 "기록 보기"에서 `다른 백업이 돌고 있다`를 본다 |
| 기록의 `Discord에 알리지 못했다` | 알리지 못한 결과가 바로 윗줄에 있다. `배포했다`이면 운영 알림 채널의 웹훅 주소를 "자동 배포 켜기"의 1로, 그 밖이면 운영 장애 채널의 것을 [alerts.md](alerts.md)의 "알림 켜기"의 2로 본다 |
| `started` | 그 버전이 있으면 이미 배포를 시작했거나 떠 있던 버전이다 |
| `yak ps -a` | 서버가 `Exited`나 `Created`면 자동 배포가 쉰다 |
| "자동 배포 켜기"의 4에 있는 `launchctl print` | 출력이 없으면 등록되지 않았다 |

## 웹훅 주소 바꾸기
운영 알림 채널의 것이다. 운영 장애 채널의 것은 [alerts.md](alerts.md)의 "웹훅 주소 바꾸기"로 한다.

주소를 아는 사람은 운영 알림 채널에 글을 쓴다. 유출되면 Discord에서 옛 웹훅을 먼저 지운다. 새 웹훅으로 "자동 배포 켜기"의 1에서 운영 알림 채널의 것을 다시 한다. 배포 스크립트는 알릴 때마다 파일을 읽어 다시 시작할 것이 없다.

확인: "자동 배포 켜기"의 1에 있는 맥미니의 확인과 같다.

## 자동 배포 멈추기
도는 배포가 있으면 끝날 때까지 기다린 뒤 끈다. 다시 켜는 명령은 "자동 배포 켜기"의 4다.
```bash
lockf -k ~/yakmeogeotgae/deploy/lock launchctl bootout gui/$(id -u)/yakmeogeotgae-deploy
```
확인: "자동 배포 켜기"의 4에 있는 `launchctl print`가 `Could not find service`를 낸다.

## 자동 배포 켜기
처음 한 번 한다. `main`에 버전이 이미 있으면 2를 건너뛴다.

1. 웹훅 주소를 넣는다. 운영 장애 채널의 주소는 [alerts.md](alerts.md)의 "알림 켜기"의 1과 2로 맥미니에 넣고, GitHub 저장소의 Settings > Secrets and variables > Actions의 `DISCORD_ALERT_WEBHOOK_URL`에도 넣는다.

   운영 알림 채널의 주소는 맥미니에만 넣는다. Discord의 운영 알림 채널에서 웹훅을 만들고, 주소를 비밀번호 관리자에 넣는다. 아래 명령에 주소를 붙여 넣고 Enter와 Ctrl-D를 누른다.
   ```bash
   cat > ~/yakmeogeotgae/secrets/discord_prod_deploy_webhook
   ```
   확인:
   ```bash
   stat -f '%Lp %N' ~/yakmeogeotgae/secrets/discord_prod_deploy_webhook
   sed 's/.*/url = "&"/' ~/yakmeogeotgae/secrets/discord_prod_deploy_webhook | curl -s -o /dev/null -w '%{http_code}\n' -K - -H 'Content-Type: application/json' -d '{"content":"운영 배포 알림 시험"}'
   ```
   기대 결과: 파일은 600이다. `204`가 나오고 채널에 "운영 배포 알림 시험"이 온다.

   확인 (노트북에서):
   ```bash
   gh secret list -R yakmeogeotgae/backend
   ```
   기대 결과: `DISCORD_ALERT_WEBHOOK_URL`이 있다.
2. `main`에 첫 버전을 병합한다("내보내기"의 1부터 3까지). 자동 배포를 켜기 전이라 운영은 바뀌지 않는다.

   확인 (노트북에서):
   ```bash
   git ls-remote --tags https://github.com/yakmeogeotgae/backend.git 'v*'
   for tag in <버전> <개발 서버의 커밋 SHA>; do docker buildx imagetools inspect ghcr.io/yakmeogeotgae/server:$tag --format '{{println .Manifest.Digest}}'; done
   ```
   기대 결과: `refs/tags/<버전>`이 나오고, 두 digest가 같다.
3. 먼저 [backup.md](backup.md)의 "백업 켜기"의 7로 백업 스크립트를 최신으로 설치한다. 그다음 배포 스크립트와 launchd 설정을 설치한다. 스크립트가 바뀌었을 때도 이 명령으로 다시 설치한다. 배포는 스크립트를 바꾸지 않는다.
   ```bash
   mkdir -p ~/.local/bin ~/Library/LaunchAgents
   git -C ~/yakmeogeotgae/repo fetch -q origin main &&
     git -C ~/yakmeogeotgae/repo show origin/main:deploy/deploy.sh > ~/.local/bin/yak-deploy.new &&
     chmod 700 ~/.local/bin/yak-deploy.new &&
     mv ~/.local/bin/yak-deploy.new ~/.local/bin/yak-deploy &&
     git -C ~/yakmeogeotgae/repo show origin/main:deploy/yakmeogeotgae-deploy.plist > ~/Library/LaunchAgents/yakmeogeotgae-deploy.plist
   ```
   확인:
   ```bash
   command -v yak-deploy
   git -C ~/yakmeogeotgae/repo show origin/main:deploy/deploy.sh | cmp - ~/.local/bin/yak-deploy && echo same
   plutil -lint ~/Library/LaunchAgents/yakmeogeotgae-deploy.plist
   ```
   기대 결과: `/.local/bin/yak-deploy`로 끝나는 경로, `same`, `OK`가 나온다.
4. launchd에 등록한다. 떠 있는 버전이 마지막 버전이 아니면 1분 안에 배포를 시작하므로, "내보내기"의 3의 시각에 한다. launchd 설정이 바뀌었을 때는 먼저 "자동 배포 멈추기"를 한다.
   ```bash
   launchctl bootstrap gui/$(id -u) ~/Library/LaunchAgents/yakmeogeotgae-deploy.plist
   ```
   확인 (5분 뒤):
   ```bash
   launchctl print gui/$(id -u)/yakmeogeotgae-deploy | grep -E 'runs =|last exit code'
   ```
   기대 결과: `runs`가 1 이상이고 `last exit code = 0`이다. "내보내기"의 4도 확인한다.
