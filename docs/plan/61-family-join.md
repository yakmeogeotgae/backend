# Plan: 초대 코드로 가족 참여

- 상태: 승인
- spec: `docs/spec/61-family-join.md`

만료 시각의 경계(R-FAMILY-5)는 `InviteCodeTest`가 확인한다. 이 티켓은 만료된 코드 하나로 거절을 확인한다. 만료된 코드는 발급하는 시각을 과거로 넘겨 만든다. 삭제된 가족은 테스트가 DB에 직접 만든다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 입력한 코드를 저장한 모양으로 바꾸는 `InviteCode.normalize` (family의 도메인 계층) | AC-3(소문자, 대문자와 소문자를 섞은 코드가 대문자 코드가 된다) |
| 2 | 코드로 초대 코드 찾기 `InviteCodeReader.findUsableByCode`, `findForJoin` | AC-3(소문자 코드로 각각 찾는다), AC-4와 AC-8(어느 가족의 것도 아닌 코드, 만료된 코드, 다시 발급하기 전의 코드는 거절한다), AC-8(다른 가족의 코드, 초대 코드가 없는 가족은 거절한다) |
| 3 | 구성원 추가 `FamilyManager.join` | AC-5(구성원 기록이 생긴다), AC-7과 R-FAMILY-2(이미 구성원이면 기록이 늘지 않는다) |
| 4 | 확인과 참여 (응용 계층) | AC-1(`joined`가 거짓이고 구성원 기록이 생기지 않는다), AC-2(가족장, 다른 구성원), AC-4(삭제된 가족의 코드), AC-5, AC-6, AC-7(가족장, 다른 구성원), AC-8(없는 가족, 삭제된 가족. 거절하면 구성원 기록이 생기지 않는다) |
| 5 | 확인과 참여 API (family의 표현 계층) | AC-1, AC-5(경로, 상태, 값의 전달, 응답의 모양) |
| 6 | E2E | 가족장이 코드를 만든다. 다른 회원이 소문자 코드로 확인해도 내 가족 목록은 비어 있다. 참여하면 구성원 목록에 보이고, 다시 확인하면 `joined`가 참이다. 코드를 다시 발급하면 이전 코드로 확인과 참여를 하지 못한다 (AC-1, AC-2, AC-3, AC-4, AC-5, AC-8) |
| 7 | 참여 기능이 없다고 적은 테스트 도우미의 설명 (`FamilyMemberRows`)을 맞춘다 | |

## 구조
- `POST /v1/invite-code-checks`: `FamilyController.findInvitedFamily` → `FamilyService.findInvitedFamily(memberId, CheckInviteCode)` → `InviteCodeReader.findUsableByCode` → `FamilyReader.find` → `FamilyReader.existsMember`.
- `POST /v1/families/{familyId}/members`: `FamilyController.joinFamily` → `FamilyService.joinFamily(memberId, JoinFamily)` → `InviteCodeReader.findForJoin` → `FamilyReader.find` → `FamilyManager.join`.
- `FamilyController`는 경로가 다른 API를 함께 가지도록 클래스의 `/families` 매핑을 메서드의 경로로 옮긴다.
- `FamilyService`의 의존은 늘지 않는다.
- `InviteCodeReader.findUsableByCode(code)`는 `InviteCode.normalize`로 바꾼 코드의 초대 코드를 찾는다. `findForJoin(familyId, code)`는 그 가족의 초대 코드 중에서 찾는다. 둘 다 없거나 만료됐으면 404다.
- `FamilyReader.find(familyId)`는 가족을 찾고, 없거나 삭제됐으면 404다. `FamilyReader.existsMember(familyId, memberId)`는 회원이 구성원인지 알려 준다.
- `FamilyManager.join(familyId, memberId)`는 구성원이 아닐 때만 `FamilyMember.join`으로 만든 구성원을 저장한다.
- 트랜잭션을 여는 곳을 새로 두지 않는다. 저장은 구성원 하나다. 코드의 확인과 저장은 한 트랜잭션이 아니다.
- 입력 DTO는 `CheckInviteCode`(코드), `JoinFamily`(가족 ID, 코드)다. 요청 DTO는 `InviteCodeCheckRequest`, `FamilyJoinRequest`다.
- 응용 DTO `InvitedFamily`는 `Family`와 `joined`를 묶는다. 응답 DTO는 확인이 `InvitedFamilyResponse`(id, 이름, `joined`), 참여가 기존 `FamilyResponse`다.
- 마이그레이션은 없다.
