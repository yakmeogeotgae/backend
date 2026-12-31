# Spec: API 공통 응답과 오류 처리

- 상태: 승인
- 관련: ADR-0005, `docs/conventions.md`의 "로그", "서버", "현재 시각", "API" (기획 없음)

## 목표
기능 API가 같은 약속을 따를 수 있게 공통 응답과 오류 처리를 만든다.

## 범위
- 할 것:
  - 공통 응답, 공통 오류 코드, 공통 예외, 전역 예외 처리기. 모양은 `docs/conventions.md`의 참고 저장소를 따른다.
  - ADR-0005의 경로 접두어, null 필드 제외, 시각 형식의 설정과 시간대 설정
  - API 문서 도구: springdoc 3.2.1과 문서 화면 (티켓 담당자의 결정)
- 안 할 것:
  - 기능 API와 기능의 오류 코드
  - Spring Security, 인증과 인가에서 나오는 401·403의 응답
  - 배포 설정, 로컬에서 앱을 띄우는 설정
- 먼저 필요: #9

## 수용 기준
아래 표의 "틀"은 `result`, `data`, `error`와 `error` 안의 `status`, `code`, `message`, `data`다. 오류 응답의 HTTP 상태는 `error.status`와 같다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | API가 성공한다 | `result`는 `SUCCESS`, `data`는 결과의 값, `error`는 null이다. 결과의 값이 없으면 `data`는 null이다 |
| AC-2 | 서버의 코드가 오류 코드를 담은 공통 예외를 던진다 | 오류 코드의 HTTP 상태로 응답한다. `result`는 `ERROR`, `data`는 null이고, `error`에 상태, 코드, 메시지가 담긴다. `error.data`는 null이다 |
| AC-3 | 요청 본문이 Bean Validation에 실패한다 | 400 `DEFAULT_VALIDATION_FAILED`다. `error.data`는 실패한 필드마다 `field`와 `reason`을 가진 목록이다 |
| AC-4 | 서버의 코드가 필드와 사유를 담아 입력 검증 실패를 던진다 | AC-3과 같은 모양으로 응답한다 |
| AC-5 | 요청 본문의 JSON이 깨졌다 / 값의 타입이 다르다 / 필수 파라미터가 없다 / 요청 파라미터가 검증에 실패한다 | 400 `DEFAULT_MALFORMED_REQUEST`다 |
| AC-6 | Spring MVC가 404, 405, 415로 요청을 거절한다 | 같은 상태의 `DEFAULT_NOT_FOUND`, `DEFAULT_METHOD_NOT_ALLOWED`, `DEFAULT_UNSUPPORTED_MEDIA_TYPE`이다 |
| AC-7 | Spring MVC의 표준 예외가 위에 없는 4xx나 5xx 상태를 가진다 | HTTP 상태는 그대로다. 코드와 메시지는 4xx면 `DEFAULT_MALFORMED_REQUEST`, 5xx면 `DEFAULT_INTERNAL_ERROR`의 것이다 |
| AC-8 | 서버가 처리하지 못한 예외가 난다 | 500 `DEFAULT_INTERNAL_ERROR`다 |
| AC-9 | 어떤 오류든 응답한다 | 응답에 스택 트레이스와 내부 예외의 메시지가 없다 |
| AC-10 | 전역 예외 처리기가 오류를 처리한다 | 오류 코드의 로그 수준으로 한 번 남긴다 |
| AC-11 | Spring MVC가 요청을 거절한다 (AC-3, AC-5, AC-6, AC-7) | 로그에 요청이 보낸 본문과 파라미터의 값이 없다 |
| AC-12 | 서버의 API를 부른다 | 경로는 `/v1`로 시작한다 |
| AC-13 | 응답의 `data`나 `error.data` 안에 값이 null인 필드가 있다 | 그 필드를 내보내지 않는다. 틀의 필드는 null이어도 내보낸다 |
| AC-14 | 응답에 시각이 있다 | `2026-11-21T08:00:00` 형식이다. 초 아래 자리는 버린다 (티켓 담당자의 결정) |
| AC-15 | 요청의 본문이나 파라미터의 시각이 오프셋 없는 ISO-8601이다 | 한국 시간으로 받는다 |
| AC-16 | 요청의 본문이나 파라미터의 시각에 `Z`나 `+09:00` 같은 오프셋이 있다 | 400 `DEFAULT_MALFORMED_REQUEST`다 (티켓 담당자의 결정) |
| AC-17 | 실행 환경의 시간대가 `Asia/Seoul`이 아니다 | 서버의 현재 시각은 `Asia/Seoul`의 시각이다 |
| AC-18 | API 문서를 켜는 설정이 없다 | 문서의 JSON과 화면이 열리지 않는다 (티켓 담당자의 결정) |
| AC-19 | 설정으로 API 문서를 켠다 | JSON과 화면이 열리고, API의 응답 모양에서 틀을 확인할 수 있다 |

## API

### 응답
성공:

```json
{
  "result": "SUCCESS",
  "data": {
    "id": "1"
  },
  "error": null
}
```

오류:

```json
{
  "result": "ERROR",
  "data": null,
  "error": {
    "status": 404,
    "code": "DEFAULT_NOT_FOUND",
    "message": "요청한 리소스를 찾을 수 없습니다.",
    "data": null
  }
}
```

입력 검증 실패:

```json
{
  "result": "ERROR",
  "data": null,
  "error": {
    "status": 400,
    "code": "DEFAULT_VALIDATION_FAILED",
    "message": "요청 값이 올바르지 않습니다.",
    "data": [
      {
        "field": "name",
        "reason": "이름은 필수입니다."
      }
    ]
  }
}
```

### 공통 오류 코드
표의 값은 티켓 담당자의 결정이다.

| 코드 | 상태 | 로그 수준 | 메시지 |
|---|---|---|---|
| `DEFAULT_MALFORMED_REQUEST` | 400 | INFO | 요청 형식이 올바르지 않습니다. |
| `DEFAULT_VALIDATION_FAILED` | 400 | INFO | 요청 값이 올바르지 않습니다. |
| `DEFAULT_UNAUTHENTICATED` | 401 | WARN | 로그인이 필요합니다. |
| `DEFAULT_FORBIDDEN` | 403 | WARN | 권한이 없습니다. |
| `DEFAULT_NOT_FOUND` | 404 | INFO | 요청한 리소스를 찾을 수 없습니다. |
| `DEFAULT_METHOD_NOT_ALLOWED` | 405 | INFO | 지원하지 않는 요청 방식입니다. |
| `DEFAULT_CONFLICT` | 409 | INFO | 요청이 현재 상태와 충돌합니다. |
| `DEFAULT_UNSUPPORTED_MEDIA_TYPE` | 415 | INFO | 지원하지 않는 요청 본문 형식입니다. |
| `DEFAULT_INTERNAL_ERROR` | 500 | ERROR | 서버 내부 오류가 발생했습니다. |

### API 문서
환경 변수 `API_DOCS_ENABLED=true` 하나로 아래 두 가지를 켠다.

| 대상 | 경로 |
|---|---|
| JSON | `/v3/api-docs` |
| 화면 | `/swagger-ui.html` |
