# Spec: 구성원 내보내기와 차단 해제

- 상태: 승인
- 관련: ADR-0005, ADR-0008, ADR-0009, ADR-0012, ADR-0013, ADR-0014, `docs/domain/family.md` R-FAMILY-1, R-FAMILY-2, R-FAMILY-3, R-FAMILY-8, R-FAMILY-10, `docs/spec/59-family-member-list.md`, `docs/spec/61-family-join.md`, `features/family.md` 구성원을 내보낸다, 차단을 푼다, `policy/family.md` FAM-9 가족장만 하는 일, FAM-14 구성원 내보내기, FAM-15 차단 해제, FAM-20 구성원 목록, `policy/member.md` MEM-16 다시 가입, `policy/notification.md` NOTI-6 내보내진 사람 안내

## 목표
가족장이 구성원을 내보내고 차단을 푼다. 내보내진 회원은 앱을 열 때 내보내진 것을 안다.

## 범위
- 할 것:
  - 구성원을 내보내고 차단하는 API
  - 내보낸 사람 목록 API와 차단 해제 API
  - 차단된 회원의 초대 코드 확인과 참여의 거절
  - 내보내짐 안내 목록 API와 안내 확인 API
- 안 할 것:
  - 내보내진 것을 알리는 푸시 (`policy/notification.md` NOTI-6 내보내진 사람 안내)
  - 새 구성원 알림 (`policy/notification.md` NOTI-5 새 구성원 알림, 알림 에픽)
  - 초대 코드 입력 제한 (#63)
  - 가족 삭제와, 삭제하는 가족의 차단과 안내의 처리 (#64)
  - 탈퇴할 때의 가족 정리 (#65)
  - 같은 회원의 안내 확인 요청과 참여 요청이 동시에 오는 경우의 처리. 참여가 취소돼 그 회원이 구성원이 아닌 경우가 있다. 차단은 없어 다시 참여한다
  - 안내 확인 요청과 같은 회원의 차단 해제 요청이 동시에 오는 경우의 처리. 늦게 저장한 쪽만 남아, 차단이 풀리지 않거나 확인한 안내가 다시 보이는 경우가 있다
  - 같은 회원의 재참여 요청 둘이 동시에 오는 경우의 처리. 두 요청 모두 성공하고 구성원 기록은 하나다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
  - 숫자가 아닌 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
- 먼저 필요: #59, #61 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다. "내보내진 회원"은 가족장이 그 가족에서 내보낸 회원이다. "세 API"는 구성원 내보내기, 내보낸 사람 목록, 차단 해제다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 가족장이 구성원을 내보낸다 (FAM-14) | 200. `data`가 비어 있다. 그 회원은 구성원 목록에 없고, 그 회원의 내 가족 목록에 그 가족이 없고, 그 회원의 구성원 목록 요청은 404 `DEFAULT_NOT_FOUND`다 |
| AC-2 | 가족장이 자신을 내보낸다 (FAM-14) | 409 `DEFAULT_CONFLICT`. 가족장은 구성원이고 차단되지 않는다 |
| AC-3 | 가족장이 그 가족의 구성원이 아닌 회원을 내보낸다. 참여한 적 없는 회원, 다른 가족의 구성원, 이미 내보낸 회원을 각각 확인한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-4 | 가족장이 아닌 구성원이 세 API를 요청한다. API마다 확인한다 (FAM-9) | 403 `DEFAULT_FORBIDDEN`. 구성원과 차단은 바뀌지 않는다 |
| AC-5 | 구성원이 아닌 회원, 내보내진 회원이 세 API를 요청한다. 없는 가족, 삭제된 가족에 요청한다. 조건마다 거절한다 | 404 `DEFAULT_NOT_FOUND`. 구성원과 차단은 바뀌지 않는다 |
| AC-6 | 내보내진 회원이 그 가족의 쓸 수 있는 코드를 확인한다, 그 코드로 참여한다. 각각 확인한다 (FAM-14) | 403 `FAMILY_BANNED`. 구성원이 되지 않는다 |
| AC-7 | 내보내진 회원이 다른 가족의 쓸 수 있는 코드로 참여한다 | 201. 그 가족의 구성원이 된다 |
| AC-8 | 가족장이 내보낸 사람 목록을 본다 (FAM-20) | 200. 그 가족에서 차단된 회원마다 id, 닉네임, 프로필 아이콘이 있다. 구성원, 차단이 풀린 회원, 다른 가족에서만 차단된 회원, 탈퇴한 회원은 없다. 차단된 회원이 없으면 빈 목록이다 |
| AC-9 | 가족장이 차단을 푼다 (FAM-15) | 200. `data`가 비어 있다. 그 회원은 내보낸 사람 목록에 없고, 구성원이 아니다 |
| AC-10 | 가족장이 그 가족에서 차단되지 않은 회원의 차단을 푼다. 구성원, 이미 차단을 푼 회원, 참여한 적 없는 회원을 각각 확인한다 | 404 `DEFAULT_NOT_FOUND` |
| AC-11 | 차단이 풀린 회원이 그 가족의 쓸 수 있는 코드를 확인하고 참여한다 (FAM-15) | 확인은 200이고 `joined`가 `false`다. 참여는 201이고, 그 회원은 구성원 목록에 다시 보인다 |
| AC-12 | 내보내진 회원이 내보내짐 안내 목록을 본다. 한 가족, 두 가족에서 내보내진 회원을 각각 확인한다 (NOTI-6) | 200. 내보낸 가족마다 가족의 id와 이름이 있다 |
| AC-13 | 내보내진 적이 없는 회원이 안내 목록을 본다. 다른 회원은 내보내졌다 | 200. 빈 목록이다 |
| AC-14 | 차단이 풀렸고 안내를 확인하지 않은 회원이 안내 목록을 본다 (R-FAMILY-10) | 200. 그 가족의 안내가 있다 |
| AC-15 | 내보내진 회원이 안내를 확인한다 (R-FAMILY-10) | 200. `data`가 비어 있다. 안내 목록에서 그 가족이 빠지고, 차단은 남는다 |
| AC-16 | 회원이 자기에게 안내가 없는 가족의 안내를 확인한다. 내보내진 적 없는 가족, 이미 확인한 가족, 다른 회원만 내보내진 가족을 각각 확인한다 | 404 `DEFAULT_NOT_FOUND`. 다른 회원의 안내는 남는다 |
| AC-17 | 차단이 풀렸고 안내를 확인하지 않은 회원이 그 가족에 다시 참여한다 (R-FAMILY-10) | 안내 목록에서 그 가족이 빠진다 |
| AC-18 | 가족장이 다시 참여한 회원을 다시 내보낸다 | 200. 그 회원은 다시 차단되고, 안내가 다시 생긴다 |

## API
모든 API는 요청 헤더에 액세스 토큰이 필요하다.

```
Authorization: Bearer 액세스 토큰
```

### 구성원 내보내기
`DELETE /v1/families/{familyId}/members/{memberId}`

`{memberId}`는 구성원 목록에서 받은 회원 id다. 내보낸 회원은 차단된다.

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": null,
  "error": null
}
```

### 내보낸 사람 목록
`GET /v1/families/{familyId}/bans`

그 가족에서 차단된 회원의 목록이다. `id`는 회원 id다. 목록의 순서는 보장하지 않는다.

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": [
    {
      "id": "2",
      "nickname": "콩이 누나",
      "profileIcon": "ICON_1"
    }
  ],
  "error": null
}
```

### 차단 해제
`DELETE /v1/families/{familyId}/bans/{memberId}`

응답은 구성원 내보내기와 같은 모양이다 (200).

### 내보내짐 안내 목록
`GET /v1/removal-notices`

요청한 회원이 확인하지 않은 내보내짐 안내의 목록이다. 앱은 열 때 이 API를 부른다. 목록의 순서는 보장하지 않는다.

응답 (200):

```json
{
  "result": "SUCCESS",
  "data": [
    {
      "familyId": "1",
      "familyName": "우리 가족"
    }
  ],
  "error": null
}
```

### 내보내짐 안내 확인
`DELETE /v1/removal-notices/{familyId}`

요청한 회원의 그 가족의 안내를 없앤다. 응답은 구성원 내보내기와 같은 모양이다 (200).

### 차단된 회원의 초대 코드
`POST /v1/invite-code-checks`와 `POST /v1/families/{familyId}/members`는 요청한 회원이 코드의 가족에서 차단됐으면 403 `FAMILY_BANNED`로 거절한다. 쓸 수 없는 코드의 응답은 지금처럼 404 `DEFAULT_NOT_FOUND`다.

### 오류 코드
새 오류 코드는 하나다.

| 코드 | 상태 | 메시지 |
|---|---|---|
| `FAMILY_BANNED` | 403 | 이 가족에 참여할 수 없습니다. 가족장에게 확인해 주세요. |

그 밖에는 `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_FORBIDDEN`(403), `DEFAULT_NOT_FOUND`(404), `DEFAULT_CONFLICT`(409)를 쓴다.

## 데이터 변경
마이그레이션 `V202612042206__add_family_member_ban.sql`

| 테이블 | 변경 |
|---|---|
| `family_member` | `banned` BOOLEAN NOT NULL DEFAULT FALSE 컬럼을 더한다. 차단된 회원이면 `TRUE`다 |
| `family_member` | `removal_notice_pending` BOOLEAN NOT NULL DEFAULT FALSE 컬럼을 더한다. 확인하지 않은 내보내짐 안내가 있으면 `TRUE`다 |

- 내보낸 구성원의 기록은 삭제 상태로 남는다(ADR-0008).
- 다시 참여하는 회원은 삭제 상태인 구성원 기록을 되살린다. 유일 제약 `uk_family_member`는 바꾸지 않는다.
