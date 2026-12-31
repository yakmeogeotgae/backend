# Plan: 개발 서버 구성

- 상태: 승인
- spec: `docs/spec/264-dev-server.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `deploy/dev/`의 Compose 설정, DB 접속 규칙, nginx 설정을 만들고 `deploy/nginx/default.conf`에 include 한 줄을 더한다. 노트북에서 띄워 확인한다 | AC-3, AC-4, AC-6을 노트북에서 먼저 |
| 2 | `deploy/README.md`에 "개발 서버"를 더하고, "맥미니의 폴더", "하면 안 되는 것", 경로 규칙의 식을 고친다. `docs/guide/documents.md`의 `deploy/README.md` 설명과 `deploy/.env.example`의 설명을 고친다 | AC-1, AC-2 |
| 3 | 맥미니에서 런북대로 개발 서버를 띄운다 | AC-3, AC-4, AC-10, AC-11 |
| 4 | 담당자가 런북대로 Cloudflare를 설정하고, 개발 서버의 터널을 띄운다 | AC-5, AC-6, AC-7, AC-8 |
| 5 | 개발 서버를 멈추고, DB를 비우고, 다시 띄운다 | AC-9 |

- 테스트 코드는 쓰지 않는다. 실행해서 확인하고 명령과 출력을 근거로 남긴다.
- 맥미니의 개발 서버 폴더와 컨테이너는 AI가 SSH로 만든다. Cloudflare 화면의 일과 터널 토큰을 맥미니에 넣는 일은 담당자가 한다. 비밀 값과 토큰은 대화에 붙이지 않는다.
- AI는 운영의 폴더와 컨테이너를 바꾸지 않는다. 읽어서 확인만 한다.
- 승인 ② 전에는 push하지 않는다. 맥미니의 `dev/repo`에 `develop`을 받고 이 티켓의 `deploy/`를 복사해 확인한다. 병합한 뒤 복사한 파일을 `develop`의 것으로 바꾸는 순서를 담당자에게 알린다.
- 서버 이미지는 맥미니에 있는 운영의 이미지를 같이 쓴다.
- 3부터 5까지에서 런북과 실제가 다르면 런북을 고친다.

## 구조
`src/`는 고치지 않는다.

### 파일
| 파일 | 내용 |
|---|---|
| `deploy/dev/compose.yaml` | 이름은 `yakmeogeotgae-dev`. 네 서비스를 `extends`로 `deploy/compose.yaml`에서 받고 다른 값만 적는다 |
| `deploy/dev/db/pg_hba.conf` | 개발 서버 컨테이너의 주소에서 온 접속만 받는다 |
| `deploy/dev/nginx/real-ip.conf` | 개발 터널의 네트워크에서 온 `CF-Connecting-IP`를 믿는다 |
| `deploy/dev/nginx/api-docs.conf` | `/swagger-ui/`와 `/v3/api-docs`를 서버로 보낸다. 문서에 적히는 서버 주소가 `https://api-dev.<도메인>`이 되게 요청의 호스트와 `https`를 넘긴다 |
| `deploy/nginx/default.conf` | `server` 안에 `include /etc/nginx/server.d/*.conf;`를 더한다. 운영에는 그 폴더가 없어 동작이 그대로다 |

### `deploy/dev/compose.yaml`이 바꾸는 값
| 항목 | 운영 | 개발 서버 |
|---|---|---|
| 터널과 nginx의 네트워크 | `172.31.241.0/24` | `172.31.243.0/24` |
| 서버와 DB의 네트워크 | `172.31.242.0/24` | `172.31.244.0/24` |
| 서버의 주소 | `172.31.242.10` | `172.31.244.10` |
| nginx의 포트 | `127.0.0.1:8080` | `127.0.0.1:8081` |
| 상한 | 서버의 메모리만 | spec의 표 |
| 서버의 환경 변수 | | `API_DOCS_ENABLED=true`, `SERVER_FORWARD_HEADERS_STRATEGY=framework` |

- 프로필은 운영과 같은 `prod`를 쓴다.
- `-f` 하나로 띄운다. 운영의 파일에 덧붙이는 방식은 `-f` 하나를 빠뜨리면 운영의 컨테이너를 개발 서버의 값으로 다시 만든다.
- 네트워크, 비밀 값, 볼륨의 선언은 `extends`가 옮기지 않아 다시 적는다. nginx의 `ports`는 `!override`로 바꾼다. `volumes`는 운영의 것에 `server.d`를 더한다.

### 맥미니의 폴더
```
~/yakmeogeotgae/dev/     700
├── repo/                개발 서버의 체크아웃. Compose는 repo/deploy/dev/compose.yaml을 읽는다
├── env                  환경 변수 파일. 600
└── secrets/             비밀 값 파일 일곱. 700, 파일은 600
```
운영의 `repo/`를 함께 쓰면, 개발 서버를 위해 받은 설정이 운영의 컨테이너를 다시 만들 때 섞인다.

### 런북의 "개발 서버"
| 절 | 내용 |
|---|---|
| 셸을 열 때마다 | 개발 서버의 함수 `yakdev`. 운영의 `yak`와 이름을 나눈다 |
| 처음 구축 | 폴더, 비밀 값 파일, 환경 변수 파일, 띄우기, Cloudflare, 접속 확인. 운영과 같은 명령은 운영의 절을 가리킨다 |
| 멈추고 켜기 | `yakdev stop`, `yakdev up -d` |
| DB 비우기 | `yakdev down -v`와 `yakdev up -d`. 실행하기 전에 이름이 `yakmeogeotgae-dev`인지 확인하는 명령 |
| 비밀 값 바꾸기 | 운영의 절과 다른 것(폴더, `yakdev`, 개발용 Firebase 프로젝트) |

### Cloudflare의 경로 규칙
```
not starts_with(http.request.uri.path, "/api/") and http.request.uri.path ne "/actuator/health" and not (http.host eq "api-dev.<도메인>" and (starts_with(http.request.uri.path, "/swagger-ui/") or starts_with(http.request.uri.path, "/v3/api-docs")))
```
