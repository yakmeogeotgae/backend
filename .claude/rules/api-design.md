---
paths:
  - "src/main/java/**/*.java"
---

# API 설계

클라이언트가 보는 API의 약속이다. 결정의 이유는 ADR-0005에, 컨트롤러와 DTO의 코드 모양은 `.claude/rules/conventions.md`에 있다. 공통 응답, 오류 코드, 전역 예외 처리기의 모양은 `shared/`의 코드가, API 문서의 모양은 `member/presentation/`의 코드가 기준이다.

## 경로와 메서드
- 경로는 `/api/v1`로 시작한다. 서버 상태 확인인 경우에는 `/actuator/health`를, 수집기가 읽는 지표인 경우에는 `/actuator/prometheus`를 쓰고, 응답을 `ApiResponse`로 감싸지 않는다.
- 경로는 자원을 가리키는 복수형 명사로 쓰고, 행위는 HTTP 메서드로 나타낸다. 예: `/api/v1/families/{id}/members`. 이렇게 나타내기 어려운 경우에는 다르게 쓰고 이유를 spec의 `API`에 적는다.
- 동사가 필요해 보이는 행위는 그 결과로 생기는 자원을 만드는 POST로 나타낸다. 예: 초대 코드를 다시 발급하는 행위는 `POST /api/v1/families/{id}/invite-code`

## PATCH
| 보낸 값 | 처리 |
|---|---|
| 보내지 않은 선택 필드 | 바꾸지 않는다 |
| 선택 항목의 `null` | 지운다 |
| 필수 항목의 `null` | 400 `DEFAULT_VALIDATION_FAILED`로 거절한다 |

## 요청과 응답의 값
- 시각은 오프셋 없는 한국 시간(KST)의 ISO-8601 형식이다. 예: `2026-11-21T08:00:00`
- 값이 null인 필드는 내보내지 않는다. `ApiResponse`의 틀은 예외다.
- 액세스 토큰과 리프레시 토큰은 `TokenResponse` 하나로 묶어 돌려준다.

## 오류
- 오류 코드의 이름은 `<기능>_<사유>`로 짓고 `ErrorCode` 안에서 기능별로 묶는다.
- 한 번 낸 오류 코드의 이름은 바꾸지 않는다. 클라이언트가 `code`로 분기한다.
- 오류 응답에 스택 트레이스와 내부 예외의 메시지를 절대 담지 않는다.

여러 줄에 맞는 요청은 위의 줄을 따른다.

| 상황 | 응답 |
|---|---|
| nginx의 요청 횟수 제한에 걸렸다. 서버에 전달하지 않는다 | 429 `DEFAULT_TOO_MANY_REQUESTS` |
| DB의 연결, 잠금, 쿼리를 상한까지 기다렸거나 DB가 교착을 끊었다. 저장된 것이 없다. 커밋하는 도중에 DB와의 연결이 끊긴 경우에는 저장됐을 수 있다 | 503 `DEFAULT_TEMPORARILY_UNAVAILABLE` |
| enum 필드에 상수가 아닌 값이 왔다 | 400 `DEFAULT_VALIDATION_FAILED`와 그 필드의 이름 |
| 초대 코드 입력 제한에 걸렸다 | 429 `FAMILY_INVITE_ATTEMPT_LIMITED`. 자원이 없어도 같다 |
| 가족장만 하는 일을 가족장이 아닌 구성원이 요청했다. 구성원이 아닌 회원이면 아래의 404다 | 403 `DEFAULT_FORBIDDEN` |
| 회원이 볼 수 있는 자원 아래에 많아야 하나 있는 자원을 조회했는데 없다. 예: 초대 코드를 만든 적이 없는 가족의 가족장이 부른 `GET /api/v1/families/{id}/invite-code` | 200과 `null`인 `data` |
| 자원이 없거나, 삭제됐거나, 다른 가족의 자원이다. 구성원이 아닌 회원에게는 그 가족도 다른 가족의 자원이다 | 404 `DEFAULT_NOT_FOUND`. 자원이 있는지를 숨긴다 |