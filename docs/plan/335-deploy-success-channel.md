# Plan: 운영 배포 성공 알림의 채널 분리

- 상태: 승인
- spec: `docs/spec/335-deploy-success-channel.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `deploy/deploy.sh`에서 성공을 알리는 웹훅을 서버마다 고르기 | AC-1, AC-2, AC-3, AC-4 |
| 2 | 비밀 값 파일의 목록과 런북: `deploy/.env.example`, `deploy/README.md`, `prod-deploy.md`, `dev-server.md`, `alerts.md`, `secrets.md` | AC-5 |

## 구조
자바 코드는 바꾸지 않는다.

### 배포 스크립트
두 서버가 함께 쓰는 `notice_webhook`을 없애고, 서버를 고르는 `case`에서 `success_webhook`을 정한다. `alert_webhook`과 `notify`는 바꾸지 않는다.

| 변수 | 개발 서버 | 운영 |
|---|---|---|
| `success_webhook` | `~/yakmeogeotgae/dev/deploy/discord_webhook` | `~/yakmeogeotgae/secrets/discord_prod_deploy_webhook` |
| `alert_webhook` | `~/yakmeogeotgae/dev/deploy/discord_webhook` | `~/yakmeogeotgae/secrets/discord_alert_webhook` |

- 새 파일은 배포 스크립트만 읽는다. Compose의 `secrets`에 넣지 않아, 파일이 없어도 컨테이너는 뜬다.

### 런북
| 파일 | 바꿀 것 |
|---|---|
| `deploy/.env.example` | 비밀 값 파일의 목록에 `discord_prod_deploy_webhook` |
| `deploy/README.md` | 상황 표에 운영 알림 채널의 줄. 운영의 비밀 값 파일의 수와 배포 스크립트의 것. `dev/deploy/`의 웹훅을 읽는 것에서 운영의 배포를 뺀다 |
| `prod-deploy.md` | 성공이 오는 채널. "자동 배포 켜기"의 1에 웹훅을 넣고 시험하는 명령. "웹훅 주소 바꾸기" 절. `Discord에 알리지 못했다`에서 볼 파일 |
| `dev-server.md` | "웹훅 주소 바꾸기"에서 운영의 배포를 뺀다 |
| `alerts.md` | 첫 문단에서 운영의 배포 성공이 오는 채널 |
| `secrets.md` | "유출된 때"의 수와 표에 `discord_prod_deploy_webhook` |

- #334가 같은 파일(`docs/architecture.md`, `.env.example`, `README.md`, `dev-server.md`, `alerts.md`, `secrets.md`)을 고친다. 먼저 병합된 쪽을 반영하고 운영의 비밀 값 파일의 수를 다시 센다.

## 확인하는 방법
- 노트북에서 `HOME`을 임시 폴더로 바꾸고 `yak-deploy`와 `yakdev-deploy`라는 이름으로 스크립트를 실행한다. 원격은 `main`, `develop`, 태그가 있는 임시 저장소다.
- `docker`, `curl`, `yak-backup`은 가짜 명령으로 바꾼다. 가짜 `curl`은 받은 웹훅 주소와 내용을 적어, 어느 채널로 무엇이 갔는지 본다. 고치기 전의 스크립트에서 AC-1이 실패하는 것을 먼저 본다.
- 스크립트를 shellcheck로 검사한다.
- 승인 ② 전에 담당자의 확인을 받고, 맥미니의 웹훅 파일로 실제 운영 알림 채널에 하나를 보내 모양을 보인다.
