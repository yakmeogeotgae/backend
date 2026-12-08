# Spec: 약 등록

- 상태: 승인
- 관련: ADR-0005, ADR-0008, ADR-0018, `docs/domain/medication.md` R-MED-1, R-MED-2, R-MED-4, R-MED-18, `docs/spec/107-pet-register-list.md`, `features/prescription.md` 약을 등록한다, `policy/prescription.md` RX-1 약 등록, RX-2 약 목록의 소유, RX-10 약 정보, RX-15 용량 단위와 양, RX-16 약 이름, RX-18 약과 처방의 관리 권한

## 목표
가족의 구성원이 가족의 약 목록에 약을 등록한다.

## 범위
- 할 것:
  - 약을 등록하는 API
- 안 할 것:
  - 약 목록 보기, 약 수정(RX-22), 약 삭제(RX-19), 처방
  - 같은 가족에 같은 이름의 등록 요청 둘이 동시에 오는 경우의 처리 (티켓 담당자의 결정). 같은 이름의 약이 둘 생기는 경우가 있다(R-MED-2)
  - 이름의 공백 정리는 ASCII 공백만 한다. 전각 공백 같은 다른 유니코드 공백은 다른 글자처럼 저장한다
  - 이름의 제어 문자가 아닌 보이지 않는 문자(예: 폭 없는 공백)의 거절
  - 메모의 내용 검사. 메모는 줄바꿈을 포함한 모든 문자를 받고, 공백을 정리하지 않고 보낸 그대로 저장한다. 빈 문자열도 그대로 저장한다
  - 메모에 NUL 문자(U+0000)가 있는 요청의 처리. PostgreSQL이 저장을 거절해 500 `DEFAULT_INTERNAL_ERROR`로 응답하고, 약은 생기지 않는다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
  - 숫자가 아닌 가족 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
- 먼저 필요: #134 (요청 DTO는 필수 여부와 타입만 검사하고, 값의 규칙은 도메인 객체에만 둔다)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "거절"은 400 `DEFAULT_VALIDATION_FAILED`이고, `error.data`에 어긋난 요청 필드의 이름(`field`)과 사유가 있고, 약은 생기지 않는다. 글자 수는 유니코드 코드 포인트로 센다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 구성원이 규칙에 맞는 약 이름, 단위, 메모로 약을 등록한다. 가족장과 가족장이 아닌 구성원에서 각각 확인한다 (RX-1, RX-10, RX-18) | 201. 응답에 약의 id, 이름, 단위, 메모가 있다. 약은 그 가족에 속한다 |
| AC-2 | `memo`가 요청에 없거나 `null`이다 (RX-10) | 201. 메모 없이 저장하고, 응답에 `memo`가 없다 |
| AC-3 | 이름에 숫자와 기호가 있다. 예: `아포퀠 5.4mg` (RX-16) | 201. 보낸 이름 그대로 저장한다 |
| AC-4 | 이름의 앞뒤에 공백이 있거나 글자 사이에 공백이 연속한다 (RX-16) | 앞뒤 공백을 지우고 연속한 공백을 한 칸으로 줄인 값을 저장하고 응답한다 |
| AC-5 | 이름이 공백을 정리한 뒤 0자이거나 31자 이상이다. 이름에 줄바꿈이나 탭 같은 제어 문자가 있다. 조건마다 거절한다 (RX-16) | 거절한다. 1자와 30자는 받는다 |
| AC-6 | 메모가 201자 이상이다 (RX-10) | 거절한다. 200자는 받는다 |
| AC-7 | `name`, `unit`이 요청에 없거나 `null`이다. `unit`이 정한 단위가 아니다. 필드마다, 조건마다 거절한다 (RX-15) | 거절한다 |
| AC-8 | 같은 가족에 있는 약과 같은 이름이나, 영문 대소문자만 다른 이름으로 등록한다. 공백을 정리한 뒤 같은 이름도 같다. 조건마다 확인한다 (RX-16) | 409 `MEDICINE_NAME_DUPLICATED`. 약은 생기지 않는다 |
| AC-9 | 다른 가족에 있는 약과 같은 이름으로 등록한다 (RX-2) | 201 |
| AC-10 | 그 가족의 구성원이 아닌 회원이 등록한다. 없는 가족이나 삭제된 가족에 등록한다. 조건마다 확인한다 (RX-2) | 404 `DEFAULT_NOT_FOUND`. 약은 생기지 않는다 |

## API
요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id다.

```
Authorization: Bearer 액세스 토큰
```

`unit`은 아래 값 중 하나다 (RX-15).

| 값 | 단위 |
|---|---|
| `TABLET` | 정 |
| `ML` | ml |
| `MG` | mg |
| `PACKET` | 포 |
| `CAPSULE` | 캡슐 |
| `DROP` | 방울 |
| `PIECE` | 개 |
| `SPOON` | 스푼 |
| `TIMES` | 회 |

### 약 등록
`POST /v1/families/{familyId}/medicines`

요청. `name`과 `unit`은 필수이고, `memo`는 선택이다.

```json
{
  "name": "아포퀠 5.4mg",
  "unit": "TABLET",
  "memo": "밥 먹고 먹이기"
}
```

응답 (201):

```json
{
  "result": "SUCCESS",
  "data": {
    "id": "1",
    "name": "아포퀠 5.4mg",
    "unit": "TABLET",
    "memo": "밥 먹고 먹이기"
  },
  "error": null
}
```

### 오류 코드
새 오류 코드는 `MEDICINE_NAME_DUPLICATED`(409, "같은 이름의 약이 이미 있습니다.") 하나다. 그 밖에 `DEFAULT_VALIDATION_FAILED`(400), `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_NOT_FOUND`(404)를 쓴다.

## 데이터 변경
마이그레이션 `V202612081437`.

| 테이블 | 변경 |
|---|---|
| `medicine` | `family_id`(필수, `family` 참조), `name`(`VARCHAR(30)`, 필수), `unit`(`VARCHAR(30)`, 필수), `memo`(`VARCHAR(200)`)를 더한다. `family_id`에 인덱스를 둔다 |
