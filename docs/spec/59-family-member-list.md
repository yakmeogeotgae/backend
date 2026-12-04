# Spec: 구성원 목록 보기

- 상태: 승인
- 관련: ADR-0005, ADR-0009, ADR-0012, ADR-0014, `docs/domain/family.md` R-FAMILY-1, R-FAMILY-2, `docs/spec/16-auth-my-info.md`, `docs/spec/58-family-create-list.md`, `features/family.md` 구성원을 본다, `policy/family.md` FAM-17 가족 안의 이름, FAM-20 구성원 목록

## 목표
구성원이 가족의 구성원과 가족장을 본다.

## 범위
- 할 것:
  - 가족 하나의 구성원 목록 API. 구성원마다 회원 id, 닉네임, 프로필 아이콘, 가족장인지를 알려 준다
  - 내 가족 목록(#58)의 조회 쿼리에 적힌 삭제 상태를 인자로 넘기게 바꾼다 (티켓 담당자의 결정). 동작은 그대로다
- 안 할 것:
  - 내보낸 사람의 목록 (#62)
  - 탈퇴한 회원의 구성원 기록 정리와 가족장의 탈퇴 (#65). 그 전에는 탈퇴한 회원의 구성원 기록이 남고, 가족장이 탈퇴한 가족의 목록에는 가족장이 없다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`와 같다). 탈퇴한 회원은 토큰이 만료되기 전까지 속했던 가족의 목록을 본다
  - 목록의 순서. 서버는 순서를 보장하지 않는다
- 먼저 필요: #58 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 가족장과 다른 구성원이 있는 가족의 목록을 가족장이 요청한다. 가족장이 아닌 구성원이 요청한다. 각각 확인한다 (FAM-20) | 200. 구성원마다 회원 id, 닉네임, 프로필 아이콘, `leader`가 있다. `leader`는 가족장만 `true`다. 닉네임과 프로필 아이콘은 그 회원의 지금 값이다 (FAM-17) |
| AC-2 | 다른 가족에만 속한 회원, 이 가족의 구성원 기록이 삭제된 회원, 구성원 기록이 남아 있는 탈퇴한 회원이 있다 | 목록에 없다 |
| AC-3 | 구성원이 아닌 회원, 구성원 기록이 삭제된 회원이 목록을 요청한다. 없는 가족, 삭제된 가족의 목록을 요청한다. 조건마다 거절한다 (FAM-20) | 404 `DEFAULT_NOT_FOUND` |

## API
요청 헤더에 액세스 토큰이 필요하다.

```
Authorization: Bearer 액세스 토큰
```

### 구성원 목록
`GET /v1/families/{familyId}/members`

요청한 회원이 그 가족의 구성원일 때만 돌려준다. `id`는 회원의 id다. `leader`는 그 구성원이 가족장인지다.

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": [
    {
      "id": "1",
      "nickname": "콩이 누나",
      "profileIcon": "ICON_1",
      "leader": true
    },
    {
      "id": "2",
      "nickname": "콩이 형",
      "profileIcon": "ICON_2",
      "leader": false
    }
  ],
  "error": null
}
```

### 오류 코드
새 오류 코드가 없다. `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_NOT_FOUND`(404)를 쓴다.
