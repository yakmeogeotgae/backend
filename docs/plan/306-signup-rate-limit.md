# Plan: 가입의 횟수 제한과 Apple 공개 키 보관

- 상태: 승인
- spec: `docs/spec/306-signup-rate-limit.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `AppleClient`가 받은 공개 키의 목록을 필드에 두고, 목록에 없는 키 ID일 때만 다시 받기 | `AppleClientTest`에 테스트 셋. AC-3: 같은 클라이언트로 ID 토큰 둘을 확인하면 가짜 Apple 서버의 `/auth/keys`가 요청을 한 번만 받는다. AC-4: 한 번 확인한 뒤 가짜 서버의 목록을 새 키로 바꾸면 새 키로 서명한 ID 토큰을 받는다. 새 목록에도 없는 키 ID의 거절은 이미 있는 `확인하지_못하는_ID_토큰은…` 테스트가 본다. AC-5: 한 번 확인한 뒤 가짜 서버가 500으로 답하게 하면 모르는 키 ID는 소셜 로그인을 쓸 수 없다고 거절하고, 받아 둔 키의 ID 토큰은 계속 받는다 |
| 2 | `deploy/nginx/default.conf`에 가입의 제한 구역과 경로 | AC-1, AC-2: 아래 "nginx로 확인하는 방법" |
| 3 | `deploy/runbook/setup.md`의 "로그인의 횟수 제한"에 가입을 더하기 | AC-1, AC-2: 적은 명령을 2의 컨테이너에 실행해 기대 결과와 같은지 본다 |

## 구조
새 클래스와 새 공개 메서드는 없다. 서비스와 구현 계층, 트랜잭션을 여는 곳은 바뀌지 않는다.

| 파일 | 바뀌는 것 |
|---|---|
| `AppleClient` | 받은 목록을 담는 `volatile` 필드 하나. `findKey`가 그 목록에서 먼저 찾고, 없으면 `fetchKeys`로 다시 받아 필드를 바꾼 뒤 찾는다. 받지 못하면 필드를 바꾸지 않는다. 락은 쓰지 않는다 |
| `deploy/nginx/default.conf` | `limit_req_zone $binary_remote_addr zone=signup:10m rate=5r/m`과 `location = /api/v1/members`(`limit_req zone=signup burst=4 nodelay`). 로그인의 `location`과 같은 모양이다 |

- `/api/v1/members`에는 가입(`POST`)만 있다. 내 정보의 경로는 `/api/v1/members/me`라 지금의 제한을 그대로 받는다.
- 개발 서버도 `deploy/nginx/default.conf`를 쓴다. `develop`에 병합하면 개발 서버의 nginx를 자동으로 다시 만든다.

## nginx로 확인하는 방법
로컬 Docker로 확인하고, 컨테이너와 네트워크는 끝나면 지운다.

1. 임시 네트워크에 `server`라는 이름으로 8080에서 늘 200을 내는 컨테이너와, `deploy/compose.yaml`과 같은 버전의 nginx 컨테이너를 띄운다. nginx에는 `deploy/nginx/`를 붙인다.
2. 로그인을 6번 부르고 바로 가입을 6번 부른다. 둘 다 앞의 5번은 200, 6번째는 429인지 본다.
3. 12초 뒤에 가입을 두 번 부른다. 첫 번째는 200, 두 번째는 429인지 본다.
4. `/api/v1/members/me`를 6번 불러 모두 200인지 본다.
