# Plan: 운영 배포 자동화

- 상태: 승인
- spec: `docs/spec/265-production-deploy.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 백업 파일의 이름에 초 넣기: `deploy/backup/backup.sh`, `deploy/runbook/backup.md` | AC-2, AC-13 |
| 2 | 배포 스크립트를 `deploy/deploy.sh`로 옮기고 개발 서버와 운영이 함께 쓰게 나누기. 이미지 정리를 서버마다 나누기 | AC-2, AC-20, AC-22 |
| 3 | 운영의 배포: 버전 확인, 백업, 배포, 되돌리기, 채널마다 알리기 | AC-7, AC-8, AC-9, AC-10, AC-11, AC-12, AC-14, AC-15, AC-18, AC-19, AC-21 |
| 4 | 운영의 자동 배포와 launchd 설정 `deploy/yakmeogeotgae-deploy.plist` | AC-14, AC-16, AC-17, AC-23 |
| 5 | 워크플로 `.github/workflows/cd-prod.yml` | AC-1, AC-2, AC-3, AC-4, AC-5, AC-6 |
| 6 | 런북 `prod-deploy.md` 더하기, 운영의 런북을 `main`의 버전으로 바꾸기, `deploy/README.md`, `deploy/.env.example`, `docs/guide/`의 관련 문장 | AC-24, AC-25, AC-26 |
| 7 | 병합한 뒤 맥미니에 설치하고, 첫 운영 배포에서 확인 | AC-3, AC-7, AC-13, AC-22, AC-23 |

## 구조
자바 코드는 바꾸지 않는다.

### 워크플로
- 작업 `version`: 아래를 차례로 한다. 권한은 `contents: write`(git 태그), `packages: write`(이미지 태그), `actions: read`, `pull-requests: read`다.
  1. 병합 커밋의 PR을 GitHub API로 찾아 제목에서 버전을 읽는다. 커밋 메시지에서 읽으면 제목을 고치고 다시 실행해도 옛 제목이 나온다.
  2. 버전이 `main`의 마지막 git 태그보다 높은지 본다. 같은 병합 커밋에 이미 붙은 태그면 통과한다. 도중에 실패한 실행을 다시 실행하기 위해서다.
  3. 병합 커밋의 둘째 부모(`develop`)부터 첫째 부모를 따라 거슬러 올라가며, 커밋마다 `cd-dev.yml`의 실행을 GitHub API로 묻는다. 실행이 없으면 서버를 바꾸지 않은 커밋이라 앞으로 간다. 처음 나온 실행이 성공이 아니면 실패로 끝낸다. `cd-dev.yml`의 경로 목록을 옮겨 적지 않는다. 두 목록이 달라지면 옛 이미지가 나간다.
  4. `docker buildx imagetools create --prefer-index=false`로 그 이미지에 버전의 태그를 붙이고, 두 태그의 digest가 같은지 본다.
  5. GitHub API로 병합 커밋에 git 태그를 만든다. 맥미니는 git 태그를 보고 배포하므로 맨 뒤에 한다.
- 작업 `notify-failure`: `version`이 성공하지 못했을 때만 돈다. 비밀 값 `DISCORD_ALERT_WEBHOOK_URL`은 이 작업만 받는다.

### 배포 스크립트
개발 서버와 운영이 `deploy/deploy.sh` 하나를 쓴다. 설치한 이름(`yakdev-deploy`, `yak-deploy`)으로 서버를 고른다. 되돌리기와 헬스 체크를 고치면 개발 서버에서 먼저 돌아 본 것이 운영에 나간다. 설치한 파일은 따로라, 개발 서버의 것은 `develop`, 운영의 것은 `main`에서 받는다.

| 다른 것 | 개발 서버 | 운영 |
|---|---|---|
| 배포하는 값 | 커밋 SHA 40자. `develop`에 있어야 한다 | 버전. git 태그가 `main`에 있어야 한다 |
| 새 버전을 찾는 곳 | GitHub API의 `cd-dev.yml` 실행 | `git fetch`로 받은 태그 중 `main`에 있는 가장 높은 것. GitHub API는 IP마다 1시간에 60번이라 쓰지 않는다. 따닥과 개발 서버가 42번을 쓴다 |
| 확인하는 간격 | 5분 | 1분 |
| 다시 배포하지 않는 것 | 되돌린 SHA | 배포를 시작한 적이 있는 버전 |
| 고정 | 있음 | 없음. 이전 버전을 손으로 배포하면 자동 배포가 바꾸지 않는다 |
| 백업 | 없음 | 컨테이너를 바꾸기 전에 `yak-backup`. 종료 값 75(다른 백업이 도는 중)는 알리지 않는다 |
| 실패를 알리는 웹훅 | `~/yakmeogeotgae/dev/deploy/discord_webhook` | `~/yakmeogeotgae/secrets/discord_alert_webhook` |
| 정리하는 이미지 | 태그가 40자의 SHA인 것 | 태그가 버전인 것 |

- 성공은 두 서버 모두 `~/yakmeogeotgae/dev/deploy/discord_webhook`으로 알린다.
- 백업은 몇 분이 걸리는 경우가 있어, 백업한 뒤에 밤 11시 50분이 지났는지 다시 본다.
- 1분마다 도는 `git fetch`에는 시간 제한을 둔다. 끝나지 않으면 잠금을 쥔 채 남아 자동 배포가 멈춘다.

### 맥미니의 파일
| 위치 | 내용 |
|---|---|
| `~/.local/bin/yak-deploy` | 배포 스크립트의 복사본 |
| `~/yakmeogeotgae/deploy/` (700) | 배포를 시작한 버전, 알린 버전의 기록과 잠금 |
| `~/yakmeogeotgae/repo/` | 운영의 버전에 고정한 폴더. 수집기도 이 폴더의 설정을 읽는다 |
| `~/Library/Logs/yakmeogeotgae-deploy.log` | 배포 기록 |

## 확인하는 방법
`cd-prod.yml`은 `main`에 병합해야 돈다. 병합 전에는 노트북에서 확인하고, 작업 7은 병합한 뒤에 한다.

- 배포 스크립트: `HOME`을 임시 폴더로 바꾸고 가짜 비밀 값으로 운영과 개발 서버의 Compose를 띄운다. 원격은 `main`과 태그가 있는 임시 저장소다. 뜨지 않는 버전은 바로 끝나는 이미지로 만든다.
- 시각(AC-16), 백업의 결과(AC-11, AC-12), 이미지 받기(AC-19), Discord의 응답(AC-21)은 `PATH`의 앞에 둔 가짜 명령으로 바꾼다. 스크립트에 시험용 설정을 넣지 않는다.
- 백업의 이름(AC-13)은 노트북에서 가짜 `curl`이 받은 주소로 보고, R2에 올라가는 것은 작업 7에서 본다.
- 워크플로: 버전 읽기와 이미지 찾기(AC-4, AC-5, AC-6)는 단계의 명령을 노트북에서 실행한다. 이미지 찾기는 실제 저장소의 실행 기록을 읽기만 한다. 태그 붙이기(AC-3)는 임시 레지스트리 컨테이너에 한다.
- 결과는 명령과 출력으로 남겨 승인 ②에서 보인다. 병합한 뒤에 확인할 기준은 승인 ②에서 "병합 뒤 확인"으로 알린다.
