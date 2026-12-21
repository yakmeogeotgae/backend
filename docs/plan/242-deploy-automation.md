# Plan: 개발 서버 배포 자동화

- 상태: 승인
- spec: `docs/spec/242-deploy-automation.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 워크플로 `.github/workflows/cd-dev.yml` | AC-1, AC-2, AC-3, AC-25 |
| 2 | 배포 스크립트 `deploy/dev/deploy.sh`: 배포, 되돌리기, 알림, 옛 이미지 지우기 | AC-3, AC-6, AC-7, AC-8, AC-9, AC-12, AC-16, AC-18, AC-19, AC-20 |
| 3 | 배포 스크립트: 자동 배포와 고정 | AC-10, AC-11, AC-13, AC-14, AC-15, AC-17 |
| 4 | launchd 설정 `deploy/dev/yakmeogeotgae-dev-deploy.plist` | AC-21 |
| 5 | 런북 `deploy/README.md`, `deploy/.env.example`의 `SERVER_IMAGE` 설명 | AC-23, AC-24 |
| 6 | 병합한 뒤 맥미니에 설치하고 확인 | AC-4, AC-5, AC-21, AC-22 |

## 구조
자바 코드는 바꾸지 않는다. 구조는 같은 맥미니에서 도는 따닥의 배포 스크립트(담당자의 노트북 `~/Developer/kwakmunsu/ddadak/DDD_14_TTADAK/server/infra/deploy/`)를 따른다.

### 워크플로
- 작업 `ci`: `ci.yml`을 불러 실행한다. `image`는 이 작업이 통과해야 돈다. 다른 워크플로가 끝난 뒤에 실행하는 `workflow_run`은 쓰지 않는다. 경로를 고르지 못하고, 실행 기록의 SHA가 CI를 돌린 커밋과 다른 경우가 있어 맥미니가 마지막 빌드를 잘못 읽는다.
- 작업 `image`: `ubuntu-24.04-arm`에서 Liberica 25로 `./gradlew bootJar`를 하고, 캐시 없이 베이스 이미지를 새로 받아 이미지를 만들어 올린다. GHCR 로그인은 `GITHUB_TOKEN`으로 한다. 이미지에 라벨 `org.opencontainers.image.source`를 붙여 패키지를 저장소에 잇는다.
- 작업 `notify-failure`: `image`가 성공하지 못했을 때만 돈다. 비밀 값 `DISCORD_DEPLOY_WEBHOOK_URL`은 이 작업만 받는다.
- `ci.yml`은 PR과 `cd-dev.yml`의 호출에서만 돈다. `develop`의 push를 빼서 병합한 뒤에 CI가 두 번 돌지 않게 한다. 이미지를 만들지 않는 병합에서는 CI가 돌지 않는다. PR에서 최신 `develop`을 반영하고 이미 검사했다(담당자 결정).

### 맥미니의 파일
| 위치 | 내용 |
|---|---|
| `~/.local/bin/yakdev-deploy` | 배포 스크립트의 복사본. 배포할 때마다 저장소 폴더가 바뀌어 그 밖에 둔다 |
| `~/yakmeogeotgae/dev/deploy/` (700) | `pinned`, `failed`, `pull-failed`, `lock`, `discord_webhook`(600) |
| `~/Library/LaunchAgents/` | launchd 설정. `StartInterval`은 300초 |
| `~/Library/Logs/yakmeogeotgae-dev-deploy.log` | 배포 기록 |

### 배포 스크립트
- 떠 있는 버전은 `yakmeogeotgae-dev-server-1` 컨테이너의 이미지 태그로 읽는다. 지금 떠 있는 `yakmeogeotgae-server:<SHA>`도 태그가 SHA라 그대로 읽힌다.
- 마지막 빌드는 GitHub API로 `cd-dev.yml`의 실행 중 `develop`의 push로 성공한 마지막 것을 토큰 없이 묻는다. API는 IP마다 1시간에 60번까지 받고, 따닥이 30번을 쓴다. 5분마다 물으면 12번이다.
- 이미지는 빈 Docker 설정 폴더로 받아 저장된 로그인을 쓰지 않는다. 그 설정에는 OrbStack의 context가 없어 Docker의 주소를 함께 넘긴다.
- 저장소 폴더는 배포 전의 커밋으로 되돌린다. 떠 있던 이미지의 SHA와 다른 경우가 있다.
- 다시 만들 컨테이너는 배포 전과 새 커밋의 파일 차이로 고른다. git이 파일을 새로 만들면 떠 있는 컨테이너가 그 파일을 잃어, `restart`가 아니라 다시 만든다.

| 바뀐 경로 | 다시 만드는 컨테이너 |
|---|---|
| `deploy/nginx/`, `deploy/dev/nginx/` | nginx |
| `deploy/db/`, `deploy/dev/db/` | DB |
| `compose.yaml` 둘 | Compose가 바뀐 것을 고른다 |

- 웹훅 주소는 명령의 인자로 넘기지 않는다. 프로세스 목록에 보인다. `curl`의 오류도 기록에 남기지 않는다.
- JSON은 `echo`가 아니라 `printf`로 `jq`에 넘긴다. macOS의 `sh`에서 `echo`는 `\n`을 줄바꿈으로 바꿔 `jq`가 실패한다(따닥에서 겪음).

## 확인하는 방법
이미지는 병합한 뒤에 처음 올라간다. 병합 전에는 노트북에서 확인하고, 작업 6은 병합한 뒤 맥미니에서 확인한다.

- 노트북: `HOME`을 임시 폴더로 바꾸고 가짜 비밀 값으로 개발 서버의 Compose를 띄운다. 이미지는 노트북에서 만들어 `ghcr.io/yakmeogeotgae/server:<develop의 SHA>`로 이름을 붙인다. 뜨지 않는 버전은 바로 끝나는 이미지로 만든다.
- 시각(AC-13), 마지막 빌드의 응답(AC-10, AC-14), Discord의 응답(AC-19)은 `PATH`의 앞에 둔 가짜 명령으로 바꾼다. 스크립트에 시험용 설정을 넣지 않는다.
- nginx와 DB의 설정이 바뀐 버전(AC-6, AC-7)은 임시 저장소를 원격으로 둔 체크아웃에서 만든다.
- 결과는 명령과 출력으로 남겨 승인 ②에서 보인다. 병합한 뒤에 확인할 기준은 승인 ②에서 "병합 뒤 확인"으로 알린다.
