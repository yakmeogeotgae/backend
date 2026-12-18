# Spec: 서버 상태 확인

- 상태: 승인
- 관련: ADR-0005, ADR-0028

## 목표
서버가 요청을 받을 수 있는지 밖에서 로그인 없이 확인한다. 배포와 장애 알림이 이 확인을 쓴다.

## 범위
- 할 것:
  - `GET /actuator/health` 하나를 로그인 없이 연다.
  - 서버와 DB의 상태를 `status` 하나로 답한다.
- 안 할 것:
  - 다른 Actuator 항목을 열지 않는다. 로그인한 회원에게도 열지 않는다.
  - `liveness`, `readiness` 같은 하위 상태 경로를 만들지 않는다.
  - 배포와 알림에서 이 확인을 부르는 설정은 하지 않는다.
  - `HEAD` 요청은 로그인 없이 열지 않는다. `HEAD`만 보내는 감시 도구는 401을 받는다.
  - DB가 응답하지 않을 때의 대기 시간을 따로 정하지 않는다. 답이 HikariCP의 연결 대기 시간(기본 30초)까지 늦다.
  - 호출 횟수를 제한하지 않는다. 부를 때마다 DB 연결을 확인한다.

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 서버와 DB가 정상일 때 로그인 없이 상태를 확인한다 | 200과 `status`가 `UP`인 본문. 다른 필드는 없다 |
| AC-2 | [문서] DB에 연결할 수 없을 때 상태를 확인한다 | 503과 `status`가 `DOWN`인 본문. 상태에 DB를 넣는 설정이 `application.yml`에 있다 |
| AC-3 | 로그인 없이 `/actuator`, `/actuator/env`, `/actuator/health/liveness`, `/actuator/health/db`를 부른다 | 401 |
| AC-4 | 로그인한 회원이 AC-3의 경로를 부른다 | 404 |

## API
`GET /actuator/health`

- 인증: 없음
- `/v1`로 시작하지 않고 `ApiResponse`로 감싸지 않는다(ADR-0005).

200
```json
{
  "status": "UP"
}
```

503
```json
{
  "status": "DOWN"
}
```
