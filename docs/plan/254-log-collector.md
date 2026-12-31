# Plan: 로그 수집기 도입

- 상태: 승인
- spec: `docs/spec/254-log-collector.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `deploy/monitoring/`의 Compose, Loki, Alloy, Grafana 설정을 만든다 | AC-9 |
| 2 | `deploy/compose.yaml`의 서버와 nginx에 로그의 이름표와 1MB 제한을 넣는다. 개발 서버는 `extends`로 받는다 | AC-10 |
| 3 | 노트북에서 운영, 개발 서버, 수집기를 함께 띄워 확인한다 | AC-1, AC-2, AC-5, AC-6, AC-7, AC-8 |
| 4 | 노트북에서 오래된 로그를 넣어 지워지는지 확인한다 | AC-3, AC-4 |
| 5 | `deploy/README.md`에 "로그 보기"를 더하고, "맥미니의 폴더", "하면 안 되는 것", 비밀 값 파일의 수, "IP 차단"의 찾기를 고친다. `deploy/.env.example`과 `docs/guide/documents.md`의 `deploy/README.md` 설명을 고친다 | AC-11 |
| 6 | Loki가 인증서를 확인하게 하고, Alloy와 Grafana가 인증서로 접속하게 한다. 런북에 인증서를 만들고 바꾸는 순서를 더한다 | AC-11, AC-12 |
| 7 | `.github/workflows/cd-dev.yml`에서 `deploy/monitoring/`을 뺀다(담당자 결정) | |
| 8 | 맥미니에서 런북대로 띄우고 확인한다 | AC-1, AC-2, AC-5, AC-7, AC-8, AC-12 |

- 테스트 코드는 쓰지 않는다. 실행해서 확인하고 명령과 출력을 근거로 남긴다. 설정 파일은 `docker compose config`, Loki의 `-verify-config`, Alloy의 `validate`로도 확인한다.
- 작업 4는 실제 보관 기간의 설정을 그대로 쓴다. 91일, 93일, 29일, 31일 전의 시각으로 로그를 넣고 지우는 작업이 돈 뒤에 조회한다. Loki는 오래된 로그를 받지 않으므로, 확인할 때만 실행 옵션으로 받게 한다.
- 작업 3에서 로그가 짧은 시간에 많이 나올 때 1MB 파일이 바뀌어도 Alloy가 빠뜨리지 않는지 본다. 빠뜨리면 제한을 스스로 바꾸지 않고 담당자에게 묻는다. 초당 1만 줄까지는 빠뜨리지 않아 1MB를 그대로 둔다(담당자 결정).
- 작업 8의 파일과 컨테이너는 AI가 SSH로 만든다. 비밀번호는 대화에 붙이지 않는다.
- 작업 8에서 이름표를 붙이려면 운영과 개발 서버의 서버와 nginx를 다시 만든다. 그동안 요청이 실패한다. 만들기 직전에 담당자의 확인을 받고, 밤 11시 50분부터 0시 10분까지는 하지 않는다.
- 승인 ② 전에는 push하지 않는다. 맥미니의 `repo`와 `dev/repo`에 이 티켓의 `deploy/`를 복사해 확인한다. 개발 서버의 자동 배포가 켜져 있으면 먼저 고정한다. 병합한 뒤 복사한 파일을 `develop`의 것으로 바꾸고 고정을 푸는 순서를 담당자에게 알린다. 원래 고정되어 있었으면 풀지 않는다.

## 구조
`src/`는 고치지 않는다.

### 파일
| 파일 | 내용 |
|---|---|
| `deploy/monitoring/compose.yaml` | 이름은 `yakmeogeotgae-monitoring`. Loki, Alloy, Grafana를 띄운다. 운영의 환경 변수 파일과 비밀 값 폴더를 같이 쓴다 |
| `deploy/monitoring/loki.yaml` | 저장 위치, 보관 기간. 기본은 30일이고 nginx의 로그만 92일이다. 92일이 지나지 않은 로그는 늦게 와도 받는다. 사용 통계를 보내지 않는다 |
| `deploy/monitoring/config.alloy` | Docker 로그를 읽어 이름표로 고르고, 라벨을 붙여 Loki로 보낸다 |
| `deploy/monitoring/grafana/datasource.yaml` | Loki를 데이터 소스로 등록한다 |
| `deploy/compose.yaml` | 서버와 nginx에 `tag: "{{.Name}}"`, `max-size: 1m`, `max-file: "3"` |

### 로그가 가는 순서
1. Docker가 컨테이너의 이름을 `attrs.tag`로 붙여 로그 파일에 쓴다. 이름표가 없는 컨테이너의 로그에는 `attrs`가 없다.
2. Alloy의 `otelcol.receiver.filelog`(공개 미리보기 단계)가 `/var/lib/docker/containers/*/*-json.log*`를 오래된 파일부터 읽고, 이름표가 `yakmeogeotgae-server-1`, `yakmeogeotgae-nginx-1`, `yakmeogeotgae-dev-server-1`, `yakmeogeotgae-dev-nginx-1`이 아닌 줄을 버린다.
3. 라벨 `env`(`prod`, `dev`)와 `service`(`server`, `nginx`)를 붙인다. 시각은 Docker가 적은 것을 쓴다. 추적 id와 IP는 값이 많아 라벨로 만들지 않고, 내용에서 찾는다.
4. 서버의 로그는 시각으로 시작하지 않는 줄을 앞줄에 붙여 한 건으로 만든다.
5. Loki가 볼륨에 저장하고 기간이 지난 것을 지운다. nginx의 오류 로그에도 IP가 적혀, nginx의 로그는 모두 92일로 둔다.

### `deploy/monitoring/compose.yaml`의 값
| 항목 | Loki | Alloy | Grafana |
|---|---|---|---|
| 이미지 | `grafana/loki:3.7.11` | `grafana/alloy:v1.23.0` | `grafana/grafana:13.4.0` |
| 네트워크 | `logs`(밖과 통하지 않음) | `logs` | `logs`, `web` |
| 포트 | 열지 않음 | 열지 않음 | `127.0.0.1:8082` |
| 볼륨 | `loki-data` | `alloy-data`(어디까지 읽었는지), Docker의 로그 폴더(읽기 전용) | 없음 |
| 메모리의 상한 | 1GB | 512MB | 512MB |

- 세 컨테이너 모두 `restart: unless-stopped`, `no-new-privileges`, `cap_drop: [ALL]`, Docker 로그 10MB 파일 3개로 둔다.
- Docker의 로그 파일은 root만 읽는다. Alloy는 root로 실행하고 권한(capability)은 모두 뺀다.
- 밖과 통하지 않는 네트워크에만 있는 컨테이너는 포트를 열지 못해, Grafana에만 `web`을 더한다.
- Grafana의 관리자 비밀번호는 비밀 값 파일 `grafana_admin_password`로 넘긴다. 볼륨이 없어, 비밀번호는 파일을 바꾸고 컨테이너를 다시 만들면 바뀐다. 화면에서 저장한 대시보드는 컨테이너를 다시 만들면 사라진다.
- Loki의 인증서는 비밀 값 파일 `loki_tls_cert`와 `loki_tls_key`다. 스스로 서명한 인증서 하나를 서버와 클라이언트가 함께 쓰고, 기간은 10년이다. Loki의 `http_tls_config`는 `RequireAndVerifyClientCert`로 두고, 내부용 gRPC는 `127.0.0.1`에서만 연다.
- 메모리의 상한은 작업 3에서 쓴 양을 재고, 모자라면 바꾼 뒤 승인 ②에서 알린다.

### 런북에서 바뀌는 것
- "로그 보기"를 새로 쓴다. 처음 띄우기, 노트북에서 접속하기(`ssh -L 8082:127.0.0.1:8082 <맥미니>`), 추적 id로 찾기, 비밀번호 바꾸기의 순서다.
- "IP 차단"의 찾기는 Grafana의 조회로 바꾼다. nginx의 Docker 로그가 3MB로 줄어, 요청이 많으면 `yak logs`에 최근 1시간이 다 남지 않는다.
- "하면 안 되는 것"에 수집기의 볼륨을 지우는 명령을 더한다.
