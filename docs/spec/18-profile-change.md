# Spec: 닉네임과 프로필 아이콘 변경

- 상태: 승인
- 관련: ADR-0005, `docs/domain/member.md` R-MEMBER-2, R-MEMBER-3, `docs/spec/15-kakao-signup.md`, `docs/spec/16-auth-my-info.md`, `features/member-login.md`, `policy/member.md` MEM-7 닉네임 길이, MEM-8 닉네임 문자, MEM-10 닉네임 변경, MEM-11 프로필 이미지

## 목표
가입한 회원이 자기 닉네임과 프로필 아이콘을 바꾼다.

## 범위
- 할 것:
  - 내 정보의 닉네임과 프로필 아이콘을 바꾸는 API. 앱은 바꾸지 않는 값도 함께 두 값을 보낸다 (티켓 담당자의 결정)
- 안 할 것:
  - 같은 회원의 변경 둘이 동시에 오는 경우의 처리 (티켓 담당자의 결정)
  - 지난 기록에 새 닉네임을 보여 주는 일 (MEM-10). 기록이 아직 없다
  - 프로필 아이콘의 실제 목록. 임시 코드(`docs/spec/15-kakao-signup.md`)를 그대로 쓴다
- 먼저 필요: #16 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "거절"은 400 `DEFAULT_VALIDATION_FAILED`이고, `error.data`에 어긋난 요청 필드의 이름(`field`)과 사유가 있고, 회원의 닉네임과 프로필 아이콘은 그대로다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 규칙에 맞는 두 값을 보낸다. 둘 다 지금의 값과 다르다 | 200. 둘 다 바뀐다. 응답과 이후의 내 정보 조회에 바뀐 값이 있다 |
| AC-2 | 한 값은 지금과 같고 다른 값만 다르다. 닉네임만 다른 경우와 아이콘만 다른 경우다 | 200. 다른 값만 바뀌고 같은 값은 그대로다 |
| AC-3 | 두 값이 모두 지금의 값과 같다 | 200. 응답에 지금의 내 정보가 있다 |
| AC-4 | 닉네임의 앞뒤에 공백이 있거나 글자 사이에 공백이 연속한다 | 15:AC-2와 같이 정리한 값을 저장하고 응답한다 |
| AC-5 | 닉네임의 길이가 AC-4의 처리 뒤 0자(빈 문자열, 공백만)나 31자 이상이다 (MEM-7) | 거절한다. 1자와 30자는 받는다 |
| AC-6 | 닉네임에 15:AC-4의 받지 않는 문자가 있다 (MEM-8). 조건마다 거절한다 | 거절한다 |
| AC-7 | `profileIcon`이 준비된 아이콘의 코드가 아니다 (MEM-11) | 거절한다 |
| AC-8 | `nickname`이나 `profileIcon`이 요청에 없거나 `null`이다. 필드마다, 없음과 `null`을 각각 거절한다 | 거절한다 |
| AC-9 | 두 값 중 하나만 AC-5~AC-8에 걸린다 | 거절한다. 규칙에 맞는 값도 바꾸지 않는다 |
| AC-10 | 토큰은 유효한데 그 회원이 없거나 삭제됐다 | 404 `DEFAULT_NOT_FOUND`로 거절한다 |

## API

### 내 정보 변경
`PATCH /v1/members/me`. 요청 헤더에 액세스 토큰이 필요하다.

요청 헤더:

```
Authorization: Bearer 액세스 토큰
```

요청. 두 필드 모두 필수다.

```json
{
  "nickname": "콩이 누나",
  "profileIcon": "ICON_2"
}
```

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": {
    "id": "1",
    "nickname": "콩이 누나",
    "profileIcon": "ICON_2"
  },
  "error": null
}
```

### 오류 코드
새 오류 코드가 없다. `DEFAULT_VALIDATION_FAILED`(400), `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_NOT_FOUND`(404)를 쓴다.

## 데이터 변경
없음.
