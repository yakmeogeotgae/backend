# Plan: 구성원 내보내기와 차단 해제

- 상태: 승인
- spec: `docs/spec/62-member-removal.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 마이그레이션, `FamilyMember`의 내보내기·차단 해제·재참여·안내 확인, `BaseEntity`의 되살리기, `Family`의 가족장 내보내기 거절 | AC-2(가족장은 내보낼 대상이 아니다), AC-6(차단된 구성원 기록은 다시 참여하지 못한다), AC-11(차단이 풀린 기록은 되살아난다), AC-15(확인하면 안내만 없어진다), AC-17(다시 참여하면 안내가 없어진다), AC-18 |
| 2 | 구성원 내보내기 (구현 계층, 응용 계층, API) | AC-1, AC-2, AC-3, AC-4, AC-5, AC-18 |
| 3 | 차단된 회원의 초대 코드 거절과 차단이 풀린 회원의 재참여 | AC-6(확인, 참여), AC-7, AC-11, AC-17 |
| 4 | 내보낸 사람 목록과 차단 해제 | AC-4, AC-5, AC-8, AC-9, AC-10 |
| 5 | 내보내짐 안내 목록과 확인 | AC-12, AC-13, AC-14, AC-15, AC-16 |
| 6 | E2E | 가족장이 구성원을 내보낸다. 내보내진 회원은 안내를 보고 확인하고, 유효한 코드로 참여하지 못한다. 가족장이 차단을 풀면 다시 참여한다 (AC-1, AC-6, AC-8, AC-9, AC-11, AC-12, AC-15) |

## 구조
- `DELETE /v1/families/{familyId}/members/{memberId}`: `FamilyController.removeMember` → `FamilyService.removeMember(memberId, familyId, targetMemberId)` → `FamilyReader.findForLeader` → `FamilyManager.remove(family, targetMemberId)`.
- `GET /v1/families/{familyId}/bans`: `FamilyController.findBannedMembers` → `FamilyService.findBannedMembers(memberId, familyId)` → `FamilyReader.findForLeader` → `FamilyReader.findBannedMemberIds` → `MemberReader.findAll`.
- `DELETE /v1/families/{familyId}/bans/{memberId}`: `FamilyController.unbanMember` → `FamilyService.unbanMember(memberId, familyId, targetMemberId)` → `FamilyReader.findForLeader` → `FamilyManager.unban`.
- `GET /v1/removal-notices`: `FamilyController.findRemovalNotices` → `FamilyService.findRemovalNotices(memberId)` → `FamilyReader.findWithRemovalNotice`.
- `DELETE /v1/removal-notices/{familyId}`: `FamilyController.confirmRemovalNotice` → `FamilyService.confirmRemovalNotice(memberId, familyId)` → `FamilyManager.confirmRemovalNotice`.
- 확인(`findInvitedFamily`)은 `FamilyReader.existsMember` 대신 `FamilyReader.existsMemberForInvite`를 부른다. 차단된 회원이면 `FamilyMember`가 거절한다.
- 참여(`joinFamily`)의 호출 순서는 그대로다. `FamilyManager.join`이 삭제 상태와 관계없이 구성원 기록을 한 번 읽는다. 기록이 없으면 만들고, 있으면 `FamilyMember.rejoin`을 부른다. `rejoin`은 차단된 기록이면 거절하고, 구성원이면 그대로 두고, 삭제 상태면 되살리고 안내를 없앤다.
- 차단과 안내는 `FamilyMember`의 필드다. 새 엔티티는 없다. 한 기록을 한 번 읽어 판단하므로, 내보내기와 겹친 참여가 차단된 기록을 되살리지 않는다.
- `Family`는 가족장을 내보낼 대상으로 받으면 거절한다.
- 트랜잭션은 `FamilyManager`의 `join`, `remove`, `unban`, `confirmRemovalNotice`가 연다. 서비스에는 두지 않는다.
- 입력 DTO와 응용 DTO는 새로 만들지 않는다. 요청 본문이 없어 식별자만 넘긴다. 서비스는 목록에 `Member`와 `Family`를 돌려준다.
- 응답 DTO는 `BannedMemberResponse`(id, 닉네임, 프로필 아이콘), `RemovalNoticeResponse`(가족 id, 가족 이름)다.
- `FamilyService`의 의존은 늘지 않는다.
