# Plan: 개발 서버의 장애 알림과 접속 기록

- 상태: 승인
- spec: `docs/spec/334-dev-alerts-access-log.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 알림 규칙: `deploy/monitoring/grafana/alerting/rules.yaml`의 아홉 규칙이 두 서버를 함께 보게 하기 | AC-1, AC-2, AC-3, AC-7, AC-8 |
| 2 | 보낼 곳과 메시지: `deploy/monitoring/grafana/alerting/contact-points.yaml`, 웹훅을 넘기는 `deploy/monitoring/compose.yaml`, `deploy/.env.example` | AC-1, AC-2, AC-3, AC-4, AC-5, AC-6, AC-8 |
| 3 | 접속 기록: `deploy/monitoring/config.alloy`에서 개발 서버의 DB를 버리는 단계 지우기 | AC-9, AC-10, AC-11 |
| 4 | 런북: `alerts.md`, `access-log.md`, `dev-server.md`, `monitoring.md`, `secrets.md`, `deploy/README.md` | AC-12 |

## 구조
자바 코드와 맥미니의 스크립트는 바꾸지 않는다.

### 규칙
- 규칙을 복사하지 않는다. 아홉 규칙의 조회에서 `env="prod"`를 빼고 결과를 `env`마다 나눈다. 걸린 알림에 `env` 라벨이 붙는다. 규칙의 수는 열다섯 그대로다.
- `sum`으로 묶는 로그의 규칙 셋은 `sum by (env, …)`로 바꾼다. 스케줄 작업의 규칙 셋은 이미 `env`로 묶는다.
- "로그 수집이 멈춤"은 `env="prod"`를 그대로 둔다.
- 설명(`summary`)의 "운영 서버"는 "서버"로 바꾼다. 어느 서버인지는 채널과 제목이 알린다.
- 제목 "운영 컨테이너의 메모리가 모자람"은 "컨테이너의 메모리가 모자람"으로 바꾼다.

### 보낼 곳
| 알림 | 채널 | 해결 |
|---|---|---|
| `DatasourceError` | 운영 장애 | 알리지 않음 |
| `env="dev"`이고 `notify_resolved="false"` | 개발 장애 | 알리지 않음 |
| `env="dev"` | 개발 장애 | 알림 |
| 그 밖의 `notify_resolved="false"` | 운영 장애 | 알리지 않음 |
| 그 밖 | 운영 장애 | 알림 |

- 묶는 시간과 다시 알리는 간격은 운영과 같다.
- `env` 라벨이 없는 알림(맥미니, 처음부터 값이 없는 규칙)은 운영 장애 채널로 간다.
- 제목의 틀에 `env`가 `dev`이면 `[개발] `을 붙인다. "할 일"이 가리키는 런북의 이름에는 붙이지 않는다.

```
## 🚨 [개발] 서버가 답하지 않음
- 서버가 2분 동안 답하지 않습니다. 수집기가 멈춰 서버의 상태를 모르는 것일 수도 있습니다. (12/28 21:03부터)
**할 일** 런북 alerts.md의 "알림마다 할 일" → "서버가 답하지 않음"
```

### 웹훅
- 비밀 값 파일 `discord_dev_alert_webhook`을 더한다. 수집기의 다른 비밀 값처럼 운영의 폴더(`SECRETS_DIR`)에 두고, Compose의 `secrets`로 Grafana에만 넘긴다. 맥미니에는 넣어 뒀다.
- 파일이 없이 수집기를 다시 만들면 Grafana가 뜨지 않는다. 런북에서 파일이 있는지 보는 명령과 파일의 수를 고친다.
- 배포와 IP 차단이 읽는 `dev/deploy/discord_webhook`은 배포·개발 채널의 것이라 바꾸지 않는다.

### 접속 기록
- 개발 서버의 DB는 이미 접속을 기록하고 이름표가 붙는다. 명령의 기록은 새로 만드는 DB에만 켜져 있어, 지금의 DB에는 런북으로 `ALTER ROLE postgres SET log_statement = 'all'`을 실행한다.
- 보관 기간은 운영과 같은 400일이다. `loki.yaml`의 규칙이 `service`로만 골라 바꾸지 않는다.

### 런북
- `alerts.md`의 "알림마다 할 일"은 표를 하나만 둔다. 표의 앞에 개발 서버의 알림일 때 바꿔 읽을 것(명령, 포트, 컨테이너의 이름, `env`)을 적는다.
- "시험하기"에 개발 서버의 명령을 더한다.

## 확인하는 방법
- 노트북에서 격리한 Docker에 가짜 비밀 값으로 수집기와 운영, 개발 서버의 DB를 띄운다. Discord의 웹훅 둘은 받은 것을 기록하는 가짜 서버로 바꿔, 어느 채널로 무엇이 갔는지 본다.
- 서버의 지표와 로그는 이름과 이름표가 같은 가짜 컨테이너로 만든다. 아홉 규칙을 개발 서버와 운영에서 각각 걸리게 한다. 오래 기다리는 규칙은 기간을 줄인 사본으로 본다.
- 승인 ② 전에 담당자의 확인을 받고 개발 서버의 알림 하나를 실제 개발 장애 채널로 보내 모양을 보인다.
