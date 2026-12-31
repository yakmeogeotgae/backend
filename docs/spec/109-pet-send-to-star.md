# Spec: 반려동물 별로 보내기와 되돌리기

- 상태: 승인
- 관련: ADR-0005, ADR-0016, `docs/domain/pet.md` R-PET-3, R-PET-6, R-PET-7, R-PET-8, `docs/spec/62-member-removal.md`, `docs/spec/107-pet-register-list.md`, `docs/spec/108-pet-update-delete.md`, `features/pet.md` 별로 보낸다, 별로 보낸 반려동물을 본다, 되돌린다, `policy/pet.md` PET-2 떠난 반려동물의 기록, PET-5 관리 권한, PET-6 별로 보내기, PET-7 별로 보낸 것 되돌리기, PET-8 반려동물 이름, PET-10 별로 보낸 반려동물 보기

## 목표
가족장이 세상을 떠난 반려동물을 별로 보내거나 되돌리고, 구성원이 별로 보낸 반려동물을 따로 모은 목록에서 본다.

## 범위
- 할 것:
  - 반려동물을 별로 보내는 API
  - 별로 보낸 반려동물의 목록을 보는 API
  - 별로 보낸 것을 되돌리는 API
  - 별로 보낸 반려동물을 반려동물 목록(`docs/spec/107-pet-register-list.md`), 정보 수정, 삭제(`docs/spec/108-pet-update-delete.md`)의 대상에서 빼기
- 안 할 것:
  - 처방 끝내기, 기록하거나 건너뛰지 않은 복용 없애기, 알림 멈춤 (PET-6, R-PET-4) (티켓 담당자의 결정). 처방과 복용이 아직 없어, 별로 보내기는 반려동물 상태와 별로 보낸 시각만 바꾼다. 약과 처방(#6), 복용(#7), 알림(#8)의 티켓이 더한다
  - 되돌린 반려동물의 처방을 다시 활성화하기 (PET-7). 약과 처방(#6)의 티켓이 한다
  - 별로 보낸 반려동물의 지난 기록 보기와, 평소 달력의 지난 날짜에서 빼기 (PET-10). 복용(#7)의 티켓이 한다
  - 응답에 별로 보낸 시각 넣기. 기획에 없다
  - 별로 보낸 반려동물 목록의 순서. 서버는 순서를 보장하지 않는다
  - 같은 반려동물의 보내기 요청 둘이나 되돌리기 요청 둘이 동시에 오는 경우의 처리. 두 요청이 모두 성공하는 경우가 있다. 반려동물은 뒤에 끝난 요청의 상태가 된다
  - 같은 반려동물의 보내기나 되돌리기 요청이 수정이나 삭제 요청과 겹치는 경우의 처리. 먼저 끝난 요청의 변경이 사라지는 경우가 있다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
  - 숫자가 아닌 가족 id와 반려동물 id의 처리. 경로와 본문 모두 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
- 먼저 필요: #107 (병합됨), #108 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "평소 목록"은 `GET /v1/families/{familyId}/pets`의 응답이고, "별로 보낸 목록"은 `GET /v1/families/{familyId}/star-pets`의 응답이다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 가족장이 반려동물을 별로 보낸다 (PET-5, PET-6) | 201. 응답에 반려동물의 id, 종류, 이름, 아이콘이 있다. 그 반려동물은 평소 목록에 없고 별로 보낸 목록에 있다. 반려동물 상태는 별로 보냄이고 별로 보낸 시각이 있다. 삭제 상태가 아니다 |
| AC-2 | 구성원이 별로 보낸 목록을 요청한다. 그 가족에는 별로 보낸 반려동물, 함께 있는 반려동물, 삭제한 반려동물이 있고, 다른 가족에도 별로 보낸 반려동물이 있다. 가족장과 가족장이 아닌 구성원에서 각각 확인한다 (PET-10) | 200. 그 가족의 별로 보낸 반려동물의 id, 종류, 이름, 아이콘만 있다 |
| AC-3 | 별로 보낸 반려동물이 없는 가족의 구성원이 별로 보낸 목록을 요청한다 | 200. 빈 목록이다 |
| AC-4 | 가족장이 별로 보낸 반려동물을 되돌린다 (PET-5, PET-7) | 200. 그 반려동물은 평소 목록에 있고 별로 보낸 목록에 없다. 반려동물 상태는 함께 있음이고 별로 보낸 시각이 없다 |
| AC-5 | 가족장이 아닌 구성원이 반려동물을 별로 보내거나 되돌린다. 행위마다 확인한다 (PET-5, R-PET-7) | 403 `DEFAULT_FORBIDDEN`. 반려동물은 바뀌지 않는다 |
| AC-6 | 별로 보낸 반려동물과 같은 이름이나, 영문 대소문자만 다른 이름으로 같은 가족에 반려동물을 등록하거나 같은 가족의 다른 반려동물을 수정한다. 행위마다 확인한다 (PET-8, R-PET-3) | 409 `PET_NAME_DUPLICATED`. 반려동물은 생기지 않고 바뀌지 않는다 |
| AC-7 | 구성원이 별로 보낸 반려동물의 정보를 수정한다. 가족장이 별로 보낸 반려동물을 삭제한다 (R-PET-8) | 404 `DEFAULT_NOT_FOUND`. 반려동물은 바뀌지 않는다 |
| AC-8 | 가족장이 이미 별로 보낸 반려동물을 다시 별로 보낸다. 가족장이 별로 보내지 않은 반려동물을 되돌린다 | 404 `DEFAULT_NOT_FOUND`. 반려동물은 바뀌지 않는다. 별로 보낸 시각도 그대로다 |
| AC-9 | 그 가족의 구성원이 아닌 회원이 별로 보내거나, 별로 보낸 목록을 요청하거나, 되돌린다. 없는 가족이나 삭제된 가족에 같은 요청을 한다. 없는 반려동물, 삭제한 반려동물, 다른 가족의 반려동물을 별로 보내거나 되돌린다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND`. 반려동물은 바뀌지 않는다 |
| AC-10 | 별로 보내는 요청에 `petId`가 없거나 `null`이다 | 400 `DEFAULT_VALIDATION_FAILED`. `error.data`에 `petId`와 사유가 있다. 반려동물은 바뀌지 않는다 |

## API
세 API 모두 요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id이고, `{petId}`는 반려동물의 id다. 별로 보낸 반려동물은 `/pets`가 아닌 `/star-pets`의 자원이다. 경로의 모양은 차단 목록(`docs/spec/62-member-removal.md`의 `/bans`)과 같다.

```
Authorization: Bearer 액세스 토큰
```

### 별로 보내기
`POST /v1/families/{familyId}/star-pets`

요청. `petId`는 필수이고, 평소 목록에서 받은 반려동물의 id다.

```json
{
  "petId": "1"
}
```

응답 (201). 값의 종류는 `docs/spec/107-pet-register-list.md`의 등록과 같다.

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

### 별로 보낸 반려동물 목록
`GET /v1/families/{familyId}/star-pets`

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
    }
  ],
  "error": null
}
```

### 되돌리기
`DELETE /v1/families/{familyId}/star-pets/{petId}`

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

## 데이터 변경
마이그레이션 버전은 `V202612081327`이다. `pet` 테이블에 컬럼 둘을 더한다.

| 컬럼 | 값 | 내용 |
|---|---|---|
| `life_status` | `WITH_FAMILY`나 `IN_STAR`. 비어 있지 않다 | 반려동물 상태. 이미 있는 행은 `WITH_FAMILY`로 채운다 |
| `sent_to_star_at` | 시각. 비어 있는 경우가 있다 | 별로 보낸 시각. 별로 보내면 그때의 시각을 넣고, 되돌리면 비운다 |
