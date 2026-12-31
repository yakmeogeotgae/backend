# Spec: 반려동물 정보 수정과 삭제

- 상태: 승인
- 관련: ADR-0005, ADR-0008, ADR-0016, `docs/domain/pet.md` R-PET-1, R-PET-2, R-PET-3, R-PET-5, R-PET-7, `docs/spec/58-family-create-list.md`, `docs/spec/107-pet-register-list.md`, `features/pet.md` 정보를 수정한다, 잘못 등록한 반려동물을 삭제한다, `policy/pet.md` PET-3 대상 동물, PET-5 관리 권한, PET-8 반려동물 이름, PET-9 잘못 등록한 반려동물

## 목표
가족의 구성원이 반려동물의 정보를 고치고, 가족장이 잘못 등록한 반려동물을 삭제한다.

## 범위
- 할 것:
  - 반려동물의 종류, 이름, 아이콘을 수정하는 API
  - 반려동물을 삭제하는 API
- 안 할 것:
  - 사람이 남긴 복용 기록의 확인과 처방의 삭제 (PET-9, R-PET-5) (티켓 담당자의 결정). 처방과 복용 기록이 아직 없어, 가족장은 반려동물을 항상 삭제한다. 약과 처방(#6), 복용(#7)의 티켓이 더한다
  - 별로 보내기와 되돌리기와 별로 보낸 반려동물 목록 (#109)
  - 같은 가족에서 같은 이름이 되는 수정 요청이나 등록 요청 둘이 동시에 오는 경우의 처리 (티켓 담당자의 결정). 같은 이름의 반려동물이 둘 생기는 경우가 있다(R-PET-3)
  - 같은 반려동물의 삭제 요청과 수정 요청이 겹치는 경우의 처리. 삭제가 되돌아가 반려동물이 다시 보이는 경우가 있다
  - 같은 반려동물의 삭제 요청 둘이 동시에 오는 경우의 처리. 두 요청이 모두 성공하는 경우가 있다. 반려동물은 삭제된다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
  - 숫자가 아닌 가족 id와 반려동물 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
- 먼저 필요: #107 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "거절"은 400 `DEFAULT_VALIDATION_FAILED`이고, `error.data`에 어긋난 요청 필드의 이름(`field`)과 사유가 있고, 반려동물은 바뀌지 않는다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 구성원이 규칙에 맞는 종류, 이름, 아이콘으로 반려동물의 정보를 수정한다. 가족장과 가족장이 아닌 구성원에서 각각 확인한다 (PET-3, PET-5) | 200. 응답에 반려동물의 id와 새 종류, 새 이름, 새 아이콘이 있다. 그 가족의 반려동물 목록에 바뀐 값이 보인다. 이름의 공백은 58:AC-2처럼 정리한다 |
| AC-2 | 이름은 그대로 보내고 종류와 아이콘만 바꾼다 (PET-8) | 200. 종류와 아이콘이 바뀐다 |
| AC-3 | 새 이름이 58:AC-3이나 58:AC-4에서 거절하는 이름이다. `type`, `name`, `icon`이 요청에 없거나 `null`이다. `type`이나 `icon`이 준비된 값이 아니다. 필드마다, 조건마다 거절한다 (PET-3, PET-8) | 거절한다 |
| AC-4 | 같은 가족의 다른 반려동물과 같은 이름이나, 영문 대소문자만 다른 이름으로 수정한다. 조건마다 확인한다 (PET-8) | 409 `PET_NAME_DUPLICATED`. 반려동물은 바뀌지 않는다 |
| AC-5 | 가족장이 반려동물을 삭제한다 (PET-5, PET-9) | 200. 그 가족의 반려동물 목록에 그 반려동물이 없다. 반려동물은 삭제 상태가 된다 |
| AC-6 | 가족장이 아닌 구성원이 반려동물을 삭제한다 (PET-5, R-PET-7) | 403 `DEFAULT_FORBIDDEN`. 반려동물은 삭제되지 않는다 |
| AC-7 | 삭제한 반려동물과 같은 이름으로 같은 가족에 반려동물을 등록한다 (R-PET-3) | 201 |
| AC-8 | 그 가족의 구성원이 아닌 회원이 수정하거나 삭제한다. 없는 가족이나 삭제된 가족의 반려동물을 수정하거나 삭제한다. 없는 반려동물, 삭제한 반려동물, 다른 가족의 반려동물을 수정하거나 삭제한다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND`. 반려동물은 바뀌지 않는다 |

## API
두 API 모두 요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id이고, `{petId}`는 반려동물 목록에서 받은 반려동물의 id다.

```
Authorization: Bearer 액세스 토큰
```

### 반려동물 정보 수정
`PATCH /v1/families/{familyId}/pets/{petId}`

요청. `type`, `name`, `icon`은 모두 필수다. 바꾸지 않는 값도 지금의 값으로 보낸다. 값의 종류는 `docs/spec/107-pet-register-list.md`의 등록과 같다.

```json
{
  "type": "CAT",
  "name": "보리",
  "icon": "ICON_2"
}
```

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": {
    "id": "1",
    "type": "CAT",
    "name": "보리",
    "icon": "ICON_2"
  },
  "error": null
}
```

### 반려동물 삭제
`DELETE /v1/families/{familyId}/pets/{petId}`

요청 본문이 없다.

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": null,
  "error": null
}
```

### 오류 코드
새 오류 코드는 없다. `DEFAULT_VALIDATION_FAILED`(400), `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_FORBIDDEN`(403), `DEFAULT_NOT_FOUND`(404), `PET_NAME_DUPLICATED`(409)를 쓴다.
