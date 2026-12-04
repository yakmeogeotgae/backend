# Spec: 초대 코드 보기의 응답을 객체 하나로 변경

- 상태: 승인
- 관련: ADR-0005, `docs/domain/family.md` R-FAMILY-4, R-FAMILY-5, `docs/spec/60-invite-code.md`, `policy/family.md` FAM-5 초대 코드 유효 기간, FAM-9 가족장만 하는 일, FAM-12 초대 코드 만들기

## 목표
앱이 가족의 초대 코드를 목록이 아니라 코드 하나로 받는다.

## 범위
- 할 것:
  - 초대 코드 보기의 `data`를 초대 코드 객체 하나로 바꾼다. 쓸 수 있는 코드가 없으면 `data`는 `null`이다
  - 초대 코드 만들기와 보기의 경로를 `/v1/families/{familyId}/invite-code`로 바꾼다 (티켓 담당자의 결정)
  - API 설계 규칙에, 돌려줄 자원이 없는 하나뿐인 자원의 조회는 200과 `null`이라는 요구를 더한다 (티켓 담당자의 결정)
- 안 할 것:
  - 이전 경로 `/v1/families/{familyId}/invite-codes`를 남기는 것 (티켓 담당자의 결정). 이전 경로의 요청은 없는 경로의 요청이다
  - 만들기의 요청과 응답의 모양, 가족장 확인, 코드의 형식, 유효 기간의 변경. 이 spec이 바꾸지 않는 동작과 세부 케이스는 `docs/spec/60-invite-code.md`를 따른다
- 먼저 필요: #60 (병합됨)

## 수용 기준
"쓸 수 있는 코드"는 지금이 만료 시각보다 앞인 초대 코드다(R-FAMILY-5). 60:AC-3~60:AC-5의 보기 응답에서 목록 하나는 객체 하나로, 빈 목록은 `null`로 바뀐다. 거절은 60:AC-6, 60:AC-7을 따른다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 쓸 수 있는 코드가 있는 가족의 가족장이 코드를 본다 (FAM-12) | 200. `data`는 그 코드의 `code`와 `expiresAt`을 가진 객체 하나다 |
| AC-2 | 초대 코드를 만든 적이 없는 가족의 가족장이 코드를 본다. 만료된 코드만 있는 가족의 가족장이 코드를 본다. 각각 확인한다 (FAM-5, FAM-12) | 200. `data`는 `null`이다 |
| AC-3 | 가족장이 `/v1/families/{familyId}/invite-code`로 코드를 만든다 (FAM-12) | 201. 응답은 60:AC-1과 같다 |

## API
두 API 모두 요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id다.

```
Authorization: Bearer 액세스 토큰
```

경로는 단수 `invite-code`다. 가족 하나의 초대 코드는 많아야 하나라(R-FAMILY-4), 경로가 목록이 아니라 하나를 가리킨다.

### 초대 코드 만들기
`POST /v1/families/{familyId}/invite-code`

요청 본문이 없다. 초대 코드가 이미 있는 가족에서는 이전 코드를 새 코드로 바꾼다.

응답 (201):

```json
{
  "result": "SUCCESS",
  "data": {
    "code": "A1B2C3",
    "expiresAt": "2026-12-05T15:20:00"
  },
  "error": null
}
```

### 초대 코드 보기
`GET /v1/families/{familyId}/invite-code`

쓸 수 있는 코드만 돌려준다.

응답 (200). 쓸 수 있는 코드가 있을 때:

```json
{
  "result": "SUCCESS",
  "data": {
    "code": "A1B2C3",
    "expiresAt": "2026-12-05T15:20:00"
  },
  "error": null
}
```

쓸 수 있는 코드가 없을 때:

```json
{
  "result": "SUCCESS",
  "data": null,
  "error": null
}
```

### 오류 코드
새 오류 코드가 없다. `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_FORBIDDEN`(403), `DEFAULT_NOT_FOUND`(404)를 쓴다.
