# Plan: 탈퇴할 때 가족 정리

- 상태: 승인
- spec: `docs/spec/65-withdrawal-family-cleanup.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `Family`가 탈퇴하는 구성원을 뺀다. 오류 코드를 더한다 | 가족장이 아닌 구성원을 빼면 차단과 안내 없이 삭제 상태가 된다(AC-1). 혼자인 가족은 삭제된다(AC-2). 다음 가족장이 가족장이 된다(AC-3). 다음 가족장이 없거나, 자신이거나, 구성원이 아니면 거절하고 바뀌지 않는다(AC-5) |
| 2 | `FamilyManager`가 회원이 속한 모든 가족에서 회원을 뺀다 | 속한 가족마다 처리하고 삭제한 가족의 id를 돌려준다(AC-4). 내보낸 회원의 기록은 구성원으로 보지 않아 혼자인 가족이 삭제되고(AC-2), 다음 가족장이 되지 못한다(AC-5). 내보내짐 안내는 남는다(AC-2) |
| 3 | `WithdrawalManager`가 가족 정리와 초대 코드 삭제를 탈퇴의 트랜잭션에 넣는다. 구조 검사의 순환 확인에 `member`의 예외를 더하고, `auth`가 `member`를 참조하지 않는 검사를 더한다 | 삭제한 가족의 초대 코드 행이 지워진다. 초대 코드가 없어도 탈퇴한다(AC-2). 여러 가족을 한 번에 정리한다(AC-4). 거절하면 회원, 토큰, 소셜 계정, 앞에서 처리한 가족, 초대 코드가 그대로다(AC-5). 예외를 더하기 전에는 구조 검사가 실패하고 더한 뒤에는 통과한다. `auth`에 `member`의 참조를 잠시 넣으면 새 검사가 실패하는 것을 실행으로 확인한다 |
| 4 | 서비스가 다음 가족장을 넘긴다 | 거절한 탈퇴는 Apple을 부르지 않는다(AC-5) |
| 5 | 요청 DTO와 API 문서 | 담은 다음 가족장이 서비스에 넘어가고, 같은 가족은 먼저 담은 것이 넘어간다. 본문이 없으면 빈 값이 넘어간다. 거절의 상태와 코드(AC-5). 항목의 검증(AC-6) |
| 6 | E2E 여정에 단계를 더한다 | 가족장이 다음 가족장을 골라 탈퇴하면 남은 구성원의 가족 목록에서 그 구성원이 가족장이고, 구성원 목록에 탈퇴한 회원이 없다(AC-3) |

## 구조
클래스를 옮기지 않는다. 새 클래스는 입력 DTO `ChooseNextLeaders` 하나다.

### 서비스
`MemberService.withdraw(memberId, ChooseNextLeaders, RevokeAppleToken)`. 트랜잭션을 열지 않는다. 의존은 지금과 같다.

1. `withdrawalManager.withdraw(memberId, 가족 id별 다음 가족장)`
2. 로그
3. `appleTokenRevoker.revoke(...)`

### 구현 계층
`WithdrawalManager.withdraw` (`@Transactional`). `FamilyManager`와 `InviteCodeManager`를 새로 의존한다.

1. `memberManager.withdraw(memberId)`
2. `familyManager.leaveAll(memberId, 가족 id별 다음 가족장)`: 삭제한 가족의 id를 돌려준다
3. 삭제한 가족마다 `inviteCodeManager.delete(familyId)`
4. `refreshTokenManager.revokeAll(memberId)`
5. `socialAccountManager.unlink(memberId)`

`FamilyManager.leaveAll` (`@Transactional`)은 회원이 속한 가족마다 구성원 기록을 읽어 `Family`에 넘긴다.

### 도메인
`Family`가 탈퇴하는 회원, 다음 가족장(없으면 `null`), 구성원 기록, 현재 시각을 받아 판단한다.

### 구조 검사
`ArchitectureTest`의 `도메인_사이에_순환이_없다`에서 `member`가 참조하는 의존을 뺀다. `auth`가 `member`를 참조하지 않는 규칙을 더한다. 패키지 사이의 순환 검사와 다른 규칙은 그대로다.

### DTO
- 요청 DTO `MemberWithdrawRequest`: `nextLeaders`(중첩 record: `familyId`, `memberId`)를 더한다
- 입력 DTO `ChooseNextLeaders` (`member/application/dto`): 가족 id별 다음 가족장의 회원 id
- 응답 DTO는 없다
