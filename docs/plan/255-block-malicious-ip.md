# Plan: 악성 IP 자동 차단

- 상태: 승인
- spec: `docs/spec/255-block-malicious-ip.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 차단 스크립트 `deploy/block/block.sh`: 로그에서 조건에 걸린 IP 찾기, 예외 빼기 | AC-1, AC-2, AC-3, AC-4, AC-5, AC-6 |
| 2 | 차단 스크립트: Cloudflare의 목록에 넣기 | AC-1, AC-9, AC-10 |
| 3 | launchd 설정 `deploy/block/yakmeogeotgae-block.plist` | AC-1 |
| 4 | 런북 `deploy/README.md` | AC-10, AC-11 |
| 5 | 병합한 뒤 맥미니에 설치하고, Cloudflare의 규칙을 바꾸고 확인 | AC-1, AC-2, AC-3, AC-4, AC-5, AC-6, AC-7, AC-8, AC-9 |

## 구조
자바 코드, nginx와 Compose의 설정은 바꾸지 않는다. nginx의 설정에는 경로를 함께 고치라는 주석만 더한다. 설치와 실행은 개발 서버의 배포 스크립트(`deploy/dev/deploy.sh`)와 같은 방식을 쓴다.

### Cloudflare
| 항목 | 값 |
|---|---|
| 차단 목록 | IP 목록 `blocked_ips`. 무료 요금제는 계정에 목록 1개, IP 10,000개까지다. 이미 다른 목록이 있으면 멈추고 담당자에게 묻는다 |
| 규칙 `block-ip` | 식은 `ip.src in $blocked_ips`, Action은 Block. 자동과 손으로 차단한 IP가 같은 목록에 있다 |
| 규칙 `block-unknown-path` | 스크립트가 맥미니에서 돌고 예외 파일을 적은 뒤에 지운다 |
| API 키 | 권한은 `Account Filter Lists Edit` 하나, 대상은 이 계정 하나. IP 제한은 걸지 않는다. 집의 IP가 바뀌면 차단이 멈춘다 |

### 맥미니의 파일
| 위치 | 내용 |
|---|---|
| `~/.local/bin/yak-block` | 차단 스크립트의 복사본 |
| `~/yakmeogeotgae/block/` (700) | `cloudflare_token`(600), `env`(계정 id와 목록 id, 600), `allow`(예외 IP. 한 줄에 하나) |
| `~/Library/LaunchAgents/yakmeogeotgae-block.plist` | `StartInterval`은 60초 |
| `~/Library/Logs/yakmeogeotgae-block.log` | 차단한 수와 실패한 이유. 기간으로 지우지 않으므로 IP는 적지 않는다 |

### 스크립트의 순서
1. `docker logs --since 3m`으로 `yakmeogeotgae-nginx-1`과 `yakmeogeotgae-dev-nginx-1`의 접속 로그를 읽는다. 한쪽이 멈춰 있으면 다른 쪽만 본다. 1분마다 3분을 보므로, 두 번의 실행에 걸친 요청도 센다.
2. `jq`로 IP마다 세 조건을 본다. 횟수는 운영과 개발 서버를 나눠 센다. 10초와 1분은 요청마다 그 시각부터 뒤로 센다.
3. 걸린 IP가 없으면 끝낸다. Cloudflare를 부르지 않고 기록도 남기지 않는다.
4. 예외를 뺀다: 사설 IP(맥미니 안에서 부른 요청), `allow`의 IP, 맥미니의 공인 IP. 공인 IP는 `https://1.1.1.1/cdn-cgi/trace`로 IPv4와 IPv6를 묻는다. IPv4를 알아내지 못하면 이번에는 차단하지 않고 끝낸다. 맥미니에 인터넷에서 쓰는 IPv6 주소가 있는데 공인 IPv6를 알아내지 못하면 이번에는 IPv6만 차단하지 않는다.
5. 남은 IP를 메모(시각, 서버, 걸린 조건. 경로 조건이면 경로도)와 함께 목록에 한 번에 넣는다. 이미 있는 IP는 Cloudflare가 덮어쓴다. 실패하면 기록하고, 3분 안의 다음 실행이 다시 넣는다.

- IPv6는 앞의 64비트(`/64`)로 묶어 세고, 차단하고, 예외와 비교한다. 한 기기가 `/64` 안에서 주소를 바꾸고, 맥미니와 노트북의 IPv6는 뒤의 64비트가 다르다.
- 경로는 접속 로그의 `path`(쿼리를 뺀 경로)로 본다.
- API 키는 `curl -K -`로 넘긴다.

### 런북에서 바뀌는 것
- "IP 차단"을 다시 쓴다: 켜기, 차단한 IP 보기, 손으로 차단하기, 풀기, 예외 IP 적기, API 키 바꾸기.
- 푼 IP가 3분 안의 로그에 남아 있으면 다시 차단된다. 풀기의 순서에 적는다.
- "6. Cloudflare"의 표와 식, "개발 서버"의 "5. Cloudflare"에서 `block-unknown-path`를 지운다.
- 두 "접속 확인"에서 없는 경로의 기대 결과를 403에서 nginx의 404로 바꾼다. 차단을 켠 뒤에는 예외 IP에서만 실행한다고 적는다.
- "맥미니의 폴더"에 `block/`을 더한다.

## 확인하는 방법
- 노트북: `HOME`을 임시 폴더로 바꾸고, `PATH`의 앞에 둔 가짜 `docker`와 `curl`로 로그와 응답을 정한다. 스크립트에 시험용 설정을 넣지 않는다. 경계(100번과 101번, 29번과 30번, 10초와 1분의 안과 밖), IPv6, JSON이 아닌 줄, API의 실패를 본다.
- 병합 전에 진짜 Cloudflare API로 한 번 확인한다. 담당자가 목록과 API 키를 먼저 만들고, 규칙은 만들지 않는다. 문서용 IP `203.0.113.9`를 넣어 메모까지 보고 지운다. API 키는 대화에 붙이지 않는다.
- 병합 뒤 맥미니: 담당자의 휴대폰 테더링에서 조건마다 부르고, 차단된 것을 본 뒤 바로 푼다. 그 통신사의 IP를 함께 쓰는 사람이 잠깐 막힌다.
- Cloudflare의 횟수 제한이 100번을 넘는 요청을 모두 막아 AC-2가 한 번도 걸리지 않으면, 스스로 바꾸지 않고 담당자에게 묻는다.
- 맥미니에서 하는 일은 #254의 확인과 동시에 하지 않는다.
- 결과는 명령과 출력으로 남겨 승인 ②에서 보인다. 병합한 뒤에 확인할 기준은 승인 ②에서 "병합 뒤 확인"으로 알린다.
