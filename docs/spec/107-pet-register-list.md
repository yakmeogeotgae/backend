# Spec: 반려동물 등록과 목록 보기

- 상태: 승인
- 관련: ADR-0005, ADR-0008, ADR-0016, `docs/domain/pet.md` R-PET-1, R-PET-2, R-PET-3, `docs/spec/58-family-create-list.md`, `features/pet.md` 등록한다, `policy/pet.md` PET-1 반려동물 수, PET-3 대상 동물, PET-4 등록 정보, PET-5 관리 권한, PET-8 반려동물 이름, PET-11 등록 건너뛰기, `policy/member.md` MEM-8 닉네임 문자

## 목표
가족의 구성원이 반려동물을 등록하고, 가족의 반려동물 목록을 본다.

## 범위
- 할 것:
  - 반려동물을 등록하는 API
  - 가족의 반려동물 목록 API
- 안 할 것:
  - 정보 수정과 삭제(#108), 별로 보내기와 되돌리기와 별로 보낸 반려동물 목록(#109). 별로 보낸 반려동물의 이름을 다시 쓰지 못하는 규칙(PET-8)은 #109가 한다
  - 같은 가족에 같은 이름의 등록 요청 둘이 동시에 오는 경우의 처리 (티켓 담당자의 결정). 같은 이름의 반려동물이 둘 생기는 경우가 있다(R-PET-3)
  - 목록의 순서. 서버는 순서를 보장하지 않는다
  - 종류와 아이콘의 짝. 강아지와 고양이 모두 아이콘을 모두 고를 수 있다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
  - 숫자가 아닌 가족 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
- 먼저 필요: #61 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "거절"은 400 `DEFAULT_VALIDATION_FAILED`이고, `error.data`에 어긋난 요청 필드의 이름(`field`)과 사유가 있고, 반려동물은 생기지 않는다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 구성원이 규칙에 맞는 종류, 이름, 아이콘으로 반려동물을 등록한다. 가족장과 가족장이 아닌 구성원에서 각각 확인한다 (PET-3, PET-4, PET-5) | 201. 응답에 반려동물의 id, 종류, 이름, 아이콘이 있다. 그 가족의 반려동물 목록에 보인다 |
| AC-2 | 이름의 앞뒤에 공백이 있거나 글자 사이에 공백이 연속한다 (PET-8) | 58:AC-2처럼 정리한 값을 저장하고 응답한다 |
| AC-3 | 이름이 58:AC-3이나 58:AC-4에서 거절하는 이름이다. 조건마다 거절한다 (PET-8, MEM-8) | 거절한다. 1자와 30자는 받는다 |
| AC-4 | `type`, `name`, `icon`이 요청에 없거나 `null`이다. `type`이나 `icon`이 준비된 값이 아니다. 필드마다, 조건마다 거절한다 (PET-3, PET-4) | 거절한다 |
| AC-5 | 같은 가족에 있는 반려동물과 같은 이름이나, 영문 대소문자만 다른 이름으로 등록한다. 조건마다 확인한다 (PET-8) | 409 `PET_NAME_DUPLICATED`. 반려동물은 생기지 않는다 |
| AC-6 | 다른 가족에 있는 반려동물과 같은 이름으로 등록한다 (PET-8) | 201 |
| AC-7 | 반려동물 둘을 등록한 가족의 구성원이 목록을 요청한다. 다른 가족에도 반려동물이 있다 (PET-1) | 200. 두 반려동물의 id, 종류, 이름, 아이콘이 있다. 다른 가족의 반려동물은 없다 |
| AC-8 | 반려동물을 등록하지 않은 가족의 구성원이 목록을 요청한다 (PET-11) | 200. 빈 목록이다 |
| AC-9 | 그 가족의 구성원이 아닌 회원이 등록하거나 목록을 요청한다. 없는 가족이나 삭제된 가족에 등록하거나 목록을 요청한다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND`. 반려동물은 생기지 않는다 |

## API
두 API 모두 요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id다.

```
Authorization: Bearer 액세스 토큰
```

`type`은 `DOG`(강아지)나 `CAT`(고양이)다. `icon`은 `ICON_1`, `ICON_2`, `ICON_3` 중 하나다. 기획이 아이콘의 종류를 정하지 않아 `icon`의 값은 임시다(`features/pet.md` 정하지 않은 것).

### 반려동물 등록
`POST /v1/families/{familyId}/pets`

요청. `type`, `name`, `icon`은 모두 필수다.

```json
{
  "type": "DOG",
  "name": "보리",
  "icon": "ICON_1"
}
```

응답 (201):

```json
{
  "result": "SUCCESS",
  "data": {
    "id": "1",
    "type": "DOG",
    "name": "보리",
    "icon": "ICON_1"
  },
  "error": null
}
```

### 가족의 반려동물 목록
`GET /v1/families/{familyId}/pets`

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": [
    {
      "id": "1",
      "type": "DOG",
      "name": "보리",
      "icon": "ICON_1"
    },
    {
      "id": "2",
      "type": "CAT",
      "name": "나비",
      "icon": "ICON_2"
    }
  ],
  "error": null
}
```

### 오류 코드
새 오류 코드는 `PET_NAME_DUPLICATED`(409, "같은 이름의 반려동물이 이미 있습니다.") 하나다. 그 밖에 `DEFAULT_VALIDATION_FAILED`(400), `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_NOT_FOUND`(404)를 쓴다.

## 데이터 변경
마이그레이션 `V202612050720`.

| 테이블 | 변경 |
|---|---|
| `pet` | `family_id`(필수, `family` 참조), `type`(`VARCHAR(30)`, 필수), `name`(`VARCHAR(30)`, 필수), `icon`(`VARCHAR(30)`, 필수)을 더한다. `family_id`에 인덱스를 둔다 |
