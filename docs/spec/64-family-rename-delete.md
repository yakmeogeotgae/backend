# Spec: 가족 이름 변경과 가족 삭제

- 상태: 승인
- 관련: ADR-0005, ADR-0008, ADR-0012, `docs/domain/family.md` R-FAMILY-6, R-FAMILY-7, R-FAMILY-8, R-FAMILY-10, `docs/spec/58-family-create-list.md`, `docs/spec/60-invite-code.md`, `docs/spec/61-family-join.md`, `docs/spec/62-member-removal.md`, `features/family.md` 가족 이름을 바꾼다, 가족을 삭제한다, `policy/family.md` FAM-9 가족장만 하는 일, FAM-10 가족 이름, FAM-16 가족 삭제, `policy/notification.md` NOTI-6 내보내진 사람 안내

## 목표
가족장이 가족 이름을 바꾸고, 가족을 삭제한다.

## 범위
- 할 것:
  - 가족 이름을 바꾸는 API
  - 가족을 삭제하는 API. 삭제하면 그 가족의 구성원 기록을 삭제 상태로 만들고, 초대 코드 행을 지운다
  - 삭제한 가족의 내보내짐 안내를 안내 목록에 계속 담는 것
- 안 할 것:
  - 삭제한 가족의 차단 기록 정리. 삭제한 가족에는 참여하지 못하고 차단을 다루는 요청은 404라, 차단이 남아도 달라지는 것이 없다
  - 삭제하기 전의 재확인 (FAM-16). 앱이 한다
  - 탈퇴할 때의 가족 정리 (#65). 그전에는 탈퇴한 회원의 구성원 기록이 남은 가족을 삭제하지 못한다. 그 회원은 구성원 목록에 보이지 않는다
  - 구성원 내보내기와 차단 해제 (#62)
  - 삭제 요청과 같은 가족의 참여 요청이 겹치는 경우의 처리 (티켓 담당자의 결정). 두 요청이 모두 성공하고, 삭제한 가족에 삭제 상태가 아닌 구성원 기록이 남는 경우가 있다(R-FAMILY-7). 참여한 회원의 가족 목록에는 그 가족이 없다
  - 삭제 요청과 같은 가족의 이름 변경 요청이 겹치는 경우의 처리. 삭제가 되돌아가 가족이 다시 보이는 경우가 있다. 초대 코드는 지워진 채다
  - 삭제 요청과 같은 가족의 초대 코드 만들기 요청이 겹치는 경우의 처리. 삭제한 가족의 초대 코드 행이 남거나 한 요청이 500으로 실패하는 경우가 있다. 남은 코드로는 참여하지 못한다
  - 같은 가족의 삭제 요청 둘이 동시에 오는 경우의 처리. 두 요청이 모두 성공하거나 한 요청이 500으로 실패하는 경우가 있다. 가족은 삭제된다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다). 탈퇴한 가족장은 토큰이 만료되기 전까지 이름을 바꾸고 삭제한다
  - 숫자가 아닌 가족 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
- 먼저 필요: #61, #62 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 가족장이 규칙에 맞는 새 이름으로 가족 이름을 바꾼다 (FAM-9, FAM-10) | 200. 응답에 가족의 id, 새 이름, `leader: true`가 있다. 구성원의 가족 목록에 새 이름이 보인다. 이름의 공백은 58:AC-2처럼 정리한다 |
| AC-2 | 새 이름이 58:AC-3이나 58:AC-4에서 거절하는 이름이다. `name`이 요청에 없거나 `null`이다. 조건마다 거절한다 (FAM-10) | 400 `DEFAULT_VALIDATION_FAILED`. `error.data`에 `field`가 `name`인 항목과 사유가 있다. 이름은 바뀌지 않는다 |
| AC-3 | 가족장이 아닌 구성원이 가족 이름을 바꾸거나 가족을 삭제한다. 각각 확인한다 (FAM-9) | 403 `DEFAULT_FORBIDDEN`. 가족은 바뀌지 않는다 |
| AC-4 | 그 가족의 구성원이 아닌 회원이 이름을 바꾸거나 삭제한다. 없는 가족이나 삭제된 가족의 이름을 바꾸거나 삭제한다. 조건마다 거절한다 | 404 `DEFAULT_NOT_FOUND`. 가족은 바뀌지 않는다 |
| AC-5 | 다른 구성원이 없는 가족의 가족장이 가족을 삭제한다. 초대 코드가 있는 가족과 없는 가족에서 각각 확인한다 (FAM-16) | 200. 내 가족 목록에 그 가족이 없고, 구성원 목록 요청은 404 `DEFAULT_NOT_FOUND`다. 그 가족의 구성원 기록은 삭제 상태가 되고, 초대 코드 행은 남지 않는다 |
| AC-6 | 다른 구성원이 있는 가족의 가족장이 가족을 삭제한다 (FAM-16, R-FAMILY-7) | 409 `FAMILY_HAS_OTHER_MEMBERS`. 가족, 구성원 기록, 초대 코드는 요청 전과 같다 |
| AC-7 | 삭제하기 전에 쓸 수 있던 그 가족의 코드를 삭제한 뒤에 확인하거나 그 코드로 참여한다. 각각 확인한다 (FAM-16) | 404 `DEFAULT_NOT_FOUND`. 구성원 기록은 생기지 않는다 |
| AC-8 | 가족장이 구성원을 내보낸 뒤 그 가족을 삭제한다. 내보내진 회원이 내보내짐 안내 목록을 본다 (NOTI-6, R-FAMILY-10) | 200. 삭제한 가족의 id와 이름이 있다 |
| AC-9 | 내보내진 회원이 삭제한 가족의 안내를 확인한다 (R-FAMILY-10) | 200. 안내 목록에서 그 가족이 빠진다 |

## API
두 API 모두 요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id다.

```
Authorization: Bearer 액세스 토큰
```

### 가족 이름 변경
`PATCH /v1/families/{familyId}`

요청. `name`은 필수다.

```json
{
  "name": "본가"
}
```

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": {
    "id": "1",
    "name": "본가",
    "leader": true
  },
  "error": null
}
```

### 가족 삭제
`DELETE /v1/families/{familyId}`

요청 본문이 없다.

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": null,
  "error": null
}
```

### 삭제한 가족의 내보내짐 안내
`GET /v1/removal-notices`는 삭제한 가족의 안내도 담는다. `DELETE /v1/removal-notices/{familyId}`는 그 안내를 없앤다. 두 API의 요청과 응답의 모양은 `docs/spec/62-member-removal.md`와 같다.

### 오류 코드
새 오류 코드는 `FAMILY_HAS_OTHER_MEMBERS`(409, "다른 구성원이 있는 가족은 삭제할 수 없습니다.") 하나다. 그 밖에 `DEFAULT_VALIDATION_FAILED`(400), `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_FORBIDDEN`(403), `DEFAULT_NOT_FOUND`(404)를 쓴다.
