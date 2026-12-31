# Plan: 지표 수집

- 상태: 승인
- spec: `docs/spec/266-metrics-collection.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 서버에서 `/actuator/prometheus`를 연다 | AC-1, AC-2 |
| 2 | `deploy/compose.yaml`과 `deploy/dev/compose.yaml`에 네트워크 `metrics`를 더하고 서버를 연결한다 | AC-15 |
| 3 | 수집기의 Compose에 Prometheus를 더하고, Alloy가 두 서버의 지표를 읽어 넣게 한다 | AC-5, AC-12, AC-15 |
| 4 | 컨테이너와 맥미니를 재는 스크립트와 launchd 설정을 만들고, Alloy가 파일을 읽게 한다 | AC-10, AC-11 |
| 5 | Grafana에 데이터 소스와 화면을 파일로 등록한다 | AC-6, AC-7, AC-8, AC-9, AC-10, AC-11 |
| 6 | 노트북에서 운영, 개발 서버, 수집기를 함께 띄워 확인한다 | AC-1부터 AC-15까지 |
| 7 | 런북, `deploy/.env.example`, `docs/guide/documents.md`의 `deploy/README.md` 설명을 고친다 | AC-16 |

- 테스트 코드는 쓰지 않는다. AC-1과 AC-2는 Spring Boot와 Micrometer가 해 주는 일과 설정 값이라 테스트하지 않는다(`.claude/rules/testing.md`의 "쓰지 않는 테스트"). 모든 작업은 실행해서 확인하고 명령과 출력을 근거로 남긴다. 설정 파일은 `docker compose config`, `promtool check config`, `promtool check web-config`, Alloy의 `validate`, `shellcheck`, `plutil -lint`로도 확인한다.
- 작업 6의 AC-1과 AC-2는 노트북의 서버 컨테이너 안에서 로그인 없이 `/actuator/prometheus`를 불러 확인한다. AC-2는 경로에 식별자가 있는 API를 부른 뒤 본다. AC-3은 노트북의 nginx에 `/actuator/prometheus`를 불러 404를 확인한다. AC-4는 `docker compose config`에 Prometheus의 포트가 없는 것으로 확인한다.
- AC-12는 30일을 기다리지 않고, 실행 중인 Prometheus의 상태 조회에 나온 보관 기간으로 확인한다.
- 작업 6에서 Prometheus가 쓴 메모리와 하루에 느는 디스크를 재어 승인 ②에서 알린다. 메모리의 상한이 모자라면 바꾼다.
- 서버의 이미지는 `develop`에 병합한 뒤에 만들어진다. 맥미니에서는 병합한 뒤 런북대로 켜고 AC-3, AC-5, AC-6, AC-10, AC-11을 다시 확인한다. 운영 서버의 지표는 운영의 이미지를 이 버전 뒤의 것으로 바꾼 다음에 들어온다.
- 맥미니에서 켜려면 운영과 개발 서버를 다시 만든다. 그동안 요청이 실패한다. 런북의 "모든 값에 같은 것"의 시각을 피하고, 만들기 직전에 담당자의 확인을 받는다.

## 구조
서비스, 구현 계층, DTO, 트랜잭션은 바뀌지 않는다. 새 클래스와 새 공개 메서드는 없다.

### 서버
| 파일 | 바꾸는 것 |
|---|---|
| `build.gradle.kts` | `io.micrometer:micrometer-registry-prometheus`를 `runtimeOnly`로 더한다. 버전은 Spring Boot가 정한다 |
| `application.yml` | `prometheus` 항목을 읽기 전용으로 열고 웹에 노출한다. `http.server.requests`의 히스토그램을 10ms부터 10초까지로 켠다. Tomcat의 스레드 지표를 켠다(`server.tomcat.mbeanregistry.enabled`) |
| `SecurityConfig` | `GET /actuator/prometheus`를 로그인 없이 연다 |

- p95와 p99는 서버가 계산하지 않고 Prometheus가 히스토그램으로 계산한다.

### 지표가 가는 순서
1. Alloy가 30초마다 `yakmeogeotgae-server-1`과 `yakmeogeotgae-dev-server-1`의 8080 포트에서 `/actuator/prometheus`를 읽고, 라벨 `env`(`prod`, `dev`)를 붙인다. `server`라는 이름은 두 네트워크에 모두 있어 쓰지 않는다.
2. 맥미니의 launchd가 1분마다 `yak-metrics`를 실행한다. `yak-metrics`는 `docker stats`에서 이름이 `yakmeogeotgae`로 시작하는 컨테이너만 골라 메모리, 상한, CPU를 읽고, macOS의 명령으로 맥미니의 메모리, CPU, 디스크를 잰다. 임시 파일에 쓴 뒤 이름을 바꿔, Alloy가 쓰다 만 파일을 읽지 않게 한다.
3. Alloy가 그 파일을 `prometheus.exporter.unix`의 `textfile`로만 읽는다. 다른 항목은 Docker 가상 머신의 값이라 켜지 않는다. `instance` 라벨은 고정한다. 기본값은 컨테이너의 ID라 Alloy를 다시 만들 때마다 바뀐다.
4. Alloy가 Prometheus에 넣고, Grafana가 Prometheus를 조회한다.

### 파일
| 파일 | 내용 |
|---|---|
| `deploy/monitoring/compose.yaml` | Prometheus, 네트워크, 볼륨 `prometheus-data`를 더한다 |
| `deploy/monitoring/prometheus/prometheus.yml` | 스스로 읽는 대상을 두지 않는다. 이미지의 기본 파일은 자기를 HTTP로 읽어 실패한다 |
| `deploy/monitoring/prometheus/web.yml` | 인증서를 가진 접속만 받는다(`RequireAndVerifyClientCert`) |
| `deploy/monitoring/config.alloy` | 지표를 읽어 Prometheus에 넣는 부분을 더한다 |
| `deploy/monitoring/grafana/datasource.yaml` | Prometheus를 더한다. 기본 데이터 소스는 Loki 그대로다 |
| `deploy/monitoring/grafana/dashboards.yaml`, `deploy/monitoring/grafana/dashboards/server.json` | 화면 하나. 맨 위에서 `env`를 고른다. 요청, 서버, DB 연결, 컨테이너, 맥미니의 순서다 |
| `deploy/monitoring/host-metrics.sh`, `deploy/monitoring/yakmeogeotgae-metrics.plist` | 맥미니의 `~/.local/bin/yak-metrics`로 복사해 1분마다 실행한다. 모양은 `deploy/block/`과 같다 |

### Prometheus의 값
| 항목 | 값 |
|---|---|
| 이미지 | `prom/prometheus:v3.13.7` |
| 네트워크 | `logs`. 포트를 열지 않는다 |
| 메모리의 상한 | 512MB |
| 보관 기간 | 30일 |
| 받는 방법 | Alloy가 넣는다(`--web.enable-remote-write-receiver`) |

- `restart`, `no-new-privileges`, `cap_drop`, Docker 로그의 제한은 다른 수집기와 같다.
- 인증서는 비밀 값 파일 `loki_tls_cert`와 `loki_tls_key`를 같이 쓴다. 인증서의 이름이 `loki`라, 접속하는 쪽에서 확인할 이름을 `loki`로 적는다. 비밀 값 파일은 늘지 않는다.
- Alloy는 `logs`에 더해 `yakmeogeotgae_metrics`와 `yakmeogeotgae-dev_metrics`에 연결한다. 두 네트워크는 운영과 개발 서버의 Compose가 만들어, 수집기보다 두 서버를 먼저 띄워야 한다.
- 스크립트가 파일을 두는 폴더는 환경 변수 `HOST_METRICS_DIR`로 받고, Alloy에 읽기 전용으로 연결한다. 맥미니에서는 `~/yakmeogeotgae/metrics`다.

### 런북에서 바뀌는 것
- "로그 보기"를 "로그와 지표 보기"로 바꾸고 지표의 순서를 더한다.
- "맥미니의 폴더"에 `metrics/`를, "하면 안 되는 것"의 `yakmon down -v`에 지표가 지워지는 것을 더한다.
- "인증서 바꾸기"에 Prometheus가 같은 인증서를 쓰는 것과 그 확인을 더한다.
