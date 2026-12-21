# Plan: 운영 환경 설정

- 상태: 승인
- spec: `docs/spec/252-production-environment.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `deploy/README.md`의 "처음 구축"을 쓴다 | AC-1, AC-2 |
| 2 | `deploy/README.md`의 "비밀 값 바꾸기", "IP 차단", "하면 안 되는 것"을 쓴다 | AC-1, AC-2 |
| 3 | `docs/guide/documents.md`의 "문서 종류"에 `deploy/README.md`를 더한다 | AC-3 |
| 4 | 노트북에서 서버 이미지를 만들어 맥미니로 옮기고, 맥미니에서 런북대로 비밀 값 파일과 환경 변수 파일을 만들어 Compose를 띄운다 | AC-4, AC-5 |
| 5 | 담당자가 도메인을 사고, 런북대로 Cloudflare를 설정하고 터널을 띄운다 | AC-6, AC-7, AC-8, AC-9, AC-10, AC-11 |
| 6 | 런북대로 `db_app_password`를 바꾼다 | AC-12 |

- 테스트 코드는 쓰지 않는다. 실행해서 확인하고 명령과 출력을 근거로 남긴다.
- 맥미니와 Cloudflare 화면의 일은 담당자가 실행하고 출력을 대화에 알린다. 비밀 값과 터널 토큰은 대화에 붙이지 않는다.
- 승인 ② 전에는 작업 브랜치를 push하지 않는다. 맥미니는 기본 브랜치의 `deploy/`를 받고, 런북은 노트북에서 읽는다. 이 티켓이 `deploy/`의 다른 파일을 고치면 그 파일만 맥미니로 복사해 확인한다.
- 4부터 6까지에서 런북과 실제가 다르면 런북을 고친다.

## 구조
`src/`는 고치지 않는다.

### `deploy/README.md`
| 절 | 내용 |
|---|---|
| 맨 위 | 명령을 실행하는 곳(서버 전용 사용자의 로그인 셸), 맥미니의 폴더 구조, 저장소가 공개라 적지 않는 것 |
| 처음 구축 | 1. 폴더와 저장소 받기 2. 비밀 값 파일 3. 환경 변수 파일 4. 서버 이미지 옮기기 5. Compose 띄우기 6. Cloudflare 설정(spec의 표) 7. 접속 확인 8. 재시동 확인 |
| 비밀 값 바꾸기 | 유출된 때 먼저 할 일, 아래 표의 값마다의 순서와 바꾼 뒤 생기는 일 |
| IP 차단 | 접속 로그에서 IP를 찾기, Cloudflare에서 차단하고 풀기 |
| 하면 안 되는 것 | 맥미니의 Docker 전체에 미치는 명령(`docker volume prune`, `docker system prune --volumes`)과 `docker compose down -v`. 함께 도는 다른 서비스나 DB의 볼륨이 지워진다 |

SSH로 명령 하나만 실행하면 OrbStack의 `docker`가 PATH에 없다. 런북의 명령은 로그인 셸에서 실행한다고 적는다.

### 맥미니의 폴더
```
~/yakmeogeotgae/     700
├── repo/            저장소의 체크아웃. Compose는 repo/deploy/compose.yaml을 읽는다
├── env              환경 변수 파일. 600
└── secrets/         비밀 값 파일 일곱. 700, 파일은 600
```

### 서버 이미지 옮기기
노트북에서 `./gradlew bootJar`와 `docker build`로 이미지를 만들고, 태그는 커밋 SHA로 한다. `docker save`의 출력을 SSH로 맥미니의 `docker load`에 넘긴다. 환경 변수 파일의 `SERVER_IMAGE`에 그 이름을 적는다.

### 비밀 값 바꾸기
파일을 고치는 것은 모든 값이 같다.

| 파일 | 파일 밖에서 바꾸는 곳 | 다시 만드는 컨테이너 |
|---|---|---|
| `postgres_password` | DB의 `postgres` 계정 | 없음 |
| `db_app_password` | DB의 `yakmeogeotgae_app` 계정 | `server` |
| `db_migration_password` | DB의 `yakmeogeotgae_migrator` 계정 | `server` |
| `jwt_secret` | 없음 | `server` |
| `apple_private_key` | Apple 개발자 화면에서 새 키를 만들고 옛 키를 지운다. 환경 변수 파일의 `APPLE_KEY_ID` | `server` |
| `firebase_credentials` | Firebase에서 새 키를 만들고 옛 키를 지운다 | `server` |
| `tunnel_token` | Cloudflare에서 토큰을 다시 발급한다 | `tunnel` |
