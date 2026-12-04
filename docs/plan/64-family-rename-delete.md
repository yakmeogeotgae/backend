# Plan: 가족 이름 변경과 가족 삭제

- 상태: 승인
- spec: `docs/spec/64-family-rename-delete.md`

이름의 규칙은 `FamilyNameTest`가, 가족장 확인의 거절은 `FamilyReaderTest`가 확인한다. 이 티켓은 같은 판단을 다시 확인하지 않는다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 이름 변경 `Family.rename`, 삭제 `Family.delete`, 오류 코드 `FAMILY_HAS_OTHER_MEMBERS` (family의 도메인 계층) | AC-1(새 이름이 된다), AC-5(구성원이 가족장뿐이면 가족과 가족장의 구성원이 삭제 상태가 된다), AC-6과 R-FAMILY-7(다른 구성원이 있으면 거절하고 가족과 구성원이 삭제 상태가 되지 않는다) |
| 2 | 이름 변경과 삭제의 저장 `FamilyManager.rename`, `delete` | AC-1(바꾼 이름이 저장된다), AC-5와 AC-6(저장된 구성원을 읽어 가족과 구성원 기록을 삭제 상태로 저장하거나 거절한다) |
| 3 | 초대 코드 행 지우기 `InviteCodeManager.delete` | AC-5(그 가족의 행이 남지 않고 다른 가족의 행은 남는다. 초대 코드가 없는 가족도 성공한다) |
| 4 | 이름 변경과 삭제 (응용 계층) | AC-3(이름 변경, 삭제에서 각각 거절한다), AC-5(가족이 삭제되고 초대 코드 행이 없다), AC-6(거절하면 초대 코드 행이 남는다), AC-4(`FamilyReaderTest`의 가족장 확인 테스트에 표시를 더한다) |
| 5 | 이름 변경과 삭제 API, 요청 DTO (family의 표현 계층) | AC-1, AC-5(경로, 상태, 값의 전달, 응답의 모양), AC-2(`name`이 없거나 `null`인 요청의 거절, 요청 DTO의 이름 검증이 도메인과 같다) |
| 6 | E2E. 가족의 여정에 단계를 더한다 | 이름을 바꾸면 구성원의 가족 목록에 새 이름이 보인다. 다른 구성원이 있으면 삭제하지 못한다. 혼자인 가족을 삭제하면 목록에서 사라지고, 구성원 목록과 이전 코드의 확인, 참여가 거절된다. 내보내진 회원은 삭제한 가족의 안내를 보고, 확인하면 안내가 없어진다 (AC-1, AC-5~AC-9) |
| 7 | 내보내짐 안내가 있는 가족의 조회 `FamilyReader.findWithRemovalNotice` | AC-8(삭제한 가족도 찾는다) |

## 구조
- `PATCH /v1/families/{familyId}`: `FamilyController.renameFamily` → `FamilyService.renameFamily(memberId, RenameFamily)` → `FamilyReader.findForLeader` → `FamilyManager.rename(familyId, name)`.
- `DELETE /v1/families/{familyId}`: `FamilyController.deleteFamily` → `FamilyService.deleteFamily(memberId, familyId)` → `FamilyReader.findForLeader` → `FamilyManager.delete(familyId)` → `InviteCodeManager.delete(familyId)`.
- `FamilyService`의 의존은 늘지 않는다. `FamilyManager`는 `FamilyReader`에 의존한다.
- `FamilyManager.rename`은 가족을 찾아 `FamilyName`을 만들고 `Family.rename`에 넘긴다.
- `FamilyManager.delete`는 가족과 그 가족의 구성원 기록을 찾아, 지금 시각과 함께 `Family.delete(members, now)`에 넘긴다.
- `Family.delete(members, now)`는 가족장이 아닌 구성원이 있으면 거절하고(R-FAMILY-7), 없으면 가족과 받은 구성원을 삭제 상태로 만든다.
- `InviteCodeManager.delete(familyId)`는 그 가족의 초대 코드 행을 지운다.
- `FamilyReader.findWithRemovalNotice` → `FamilyRepository.findByRemovalNotice(memberId, removalNoticePending)`. 가족의 상태로 거르지 않는다. 안내 확인은 지금도 가족의 상태를 보지 않아 바꾸지 않는다.
- 트랜잭션: `FamilyService.deleteFamily`가 연다. 가족과 구성원 기록의 삭제, 초대 코드 행의 삭제를 함께 저장한다. `FamilyManager.rename`과 `delete`도 `@Transactional`이다. 잠금은 두지 않는다.
- 입력 DTO는 `RenameFamily`(가족 ID, 이름)다. 요청 DTO는 `FamilyRenameRequest`다. 이름 변경의 응답 DTO는 기존 `FamilyResponse`이고, 삭제의 응답에는 데이터가 없다.
- 마이그레이션은 없다.
