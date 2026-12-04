# Spec: 가족 만들기와 내 가족 목록

- 상태: 승인
- 관련: ADR-0005, ADR-0008, ADR-0009, `docs/domain/family.md` R-FAMILY-1, R-FAMILY-2, R-FAMILY-6, `docs/spec/15-kakao-signup.md`, `docs/spec/16-auth-my-info.md`, `features/family.md` 가족을 만든다, `policy/family.md` FAM-3 여러 가족, FAM-8 가족장, FAM-10 가족 이름, FAM-19 속한 가족이 없을 때, `policy/member.md` MEM-8 닉네임 문자

## 목표
회원이 가족을 만들고, 자기가 속한 가족을 본다.

## 범위
- 할 것:
  - 가족을 만드는 API
  - 내가 속한 가족의 목록 API. 가족마다 내가 가족장인지 알려 준다 (티켓 담당자의 결정)
- 안 할 것:
  - 구성원 목록(#59), 초대 코드와 참여(#60, #61), 이름 변경과 삭제(#64)
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (티켓 담당자의 결정). 가족장이 탈퇴한 회원인 가족이 생기는 경우가 있다
  - 같은 만들기 요청이 두 번 오는 경우의 처리. 가족이 두 개 생긴다
  - 목록의 순서. 서버는 순서를 보장하지 않는다
- 먼저 필요: #16 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "거절"은 400 `DEFAULT_VALIDATION_FAILED`이고, `error.data`에 `field`가 `name`인 항목과 사유가 있고, 가족은 생기지 않는다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 규칙에 맞는 이름으로 가족을 만든다 | 201. 응답에 가족의 id, 이름, `leader: true`가 있다. 만든 회원이 그 가족의 구성원이자 가족장이다 |
| AC-2 | 이름의 앞뒤에 공백이 있거나 글자 사이에 공백이 연속한다 | 앞뒤 공백을 지우고 연속한 공백을 한 칸으로 줄인 값을 저장하고 응답한다. 예: `  우리   가족  `은 `우리 가족`이다 |
| AC-3 | 이름의 길이가 AC-2의 처리 뒤 0자(빈 문자열, 공백만)나 31자 이상이다 (FAM-10) | 거절한다. 1자와 30자는 받는다 |
| AC-4 | 이름에 15:AC-4의 받지 않는 문자가 있다 (FAM-10, MEM-8). 조건마다 거절한다 | 거절한다 |
| AC-5 | `name`이 요청에 없거나 `null`이다. 각각 거절한다 | 거절한다 |
| AC-6 | 내 가족이나 다른 회원의 가족과 같은 이름으로 가족을 만든다 (FAM-10) | 새 가족을 만든다 |
| AC-7 | 가족에 속한 회원이 가족을 만든다 (FAM-3) | 새 가족을 만든다. 앞의 가족에도 그대로 속한다 |
| AC-8 | 자기가 만든 가족과, 다른 회원이 가족장이고 자기가 구성원인 가족에 속한 회원이 목록을 요청한다 | 200. 두 가족의 id, 이름, `leader`가 있다. `leader`는 자기가 만든 가족만 `true`다 |
| AC-9 | 목록을 요청한 회원이 구성원이 아닌 가족, 삭제된 가족, 그 회원의 구성원 기록이 삭제된 가족이 있다 | 목록에 없다 |
| AC-10 | 속한 가족이 없는 회원이 목록을 요청한다 (FAM-19) | 200. 빈 목록이다 |

## API
두 API 모두 요청 헤더에 액세스 토큰이 필요하다.

```
Authorization: Bearer 액세스 토큰
```

### 가족 만들기
`POST /v1/families`

요청. `name`은 필수다.

```json
{
  "name": "우리 가족"
}
```

응답 (201):

```json
{
  "result": "SUCCESS",
  "data": {
    "id": "1",
    "name": "우리 가족",
    "leader": true
  },
  "error": null
}
```

### 내 가족 목록
`GET /v1/families`

요청한 회원이 속한 가족만 돌려준다. `leader`는 요청한 회원이 그 가족의 가족장인지다.

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": [
    {
      "id": "1",
      "name": "우리 가족",
      "leader": true
    },
    {
      "id": "2",
      "name": "본가",
      "leader": false
    }
  ],
  "error": null
}
```

### 오류 코드
새 오류 코드가 없다. `DEFAULT_VALIDATION_FAILED`(400), `DEFAULT_UNAUTHENTICATED`(401)를 쓴다.

## 데이터 변경
마이그레이션 `V6`.

| 테이블 | 변경 |
|---|---|
| `family` | `name`(`VARCHAR(30)`, 필수), `leader_id`(필수, `member` 참조. 가족장의 회원 ID)를 더한다 |
| `family_member` (새 테이블) | `BaseEntity`의 컬럼, `family_id`(필수, `family` 참조), `member_id`(필수, `member` 참조). `family_id`와 `member_id`의 짝은 유일하다(R-FAMILY-2). `member_id`에 인덱스를 둔다 |
