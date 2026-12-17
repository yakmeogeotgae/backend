# Plan: 가족의 공개 메서드가 많은 클래스 분리

- 상태: 승인
- spec: `docs/spec/211-split-family-classes.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `FamilyMemberReader`를 만들고 `FamilyReader`의 `findMembers`, `findMemberIds`, `findBannedMembers`를 옮긴다. 알림의 `DoseGivenNotifier`, `DoseReminderSender`, `NudgeReader`, `NudgeValidator`가 새 클래스를 쓴다 | AC-1. 옮긴 조회의 테스트가 기대값의 변경 없이 통과한다 |
| 2 | `FamilyMemberReader.findWithMembers`를 더하고 서비스의 조립을 옮긴다 | AC-3, AC-5. 구성원 목록의 성공 하나와, 구성원이 아닌 회원의 거절 하나 |
| 3 | `FamilyMemberReader.findInvitedFamily`를 더하고 서비스의 조립을 옮긴다. `existsMemberForInvite`는 `FamilyMemberReader`의 비공개 메서드가 된다 | AC-4, AC-5. 구성원인 회원은 이미 구성원이고, 차단이 풀린 회원은 구성원이 아니다 |
| 4 | `FamilyMemberManager`를 만들고 `FamilyManager`의 `join`, `remove`, `unban`, `confirmRemovalNotice`를 옮긴다 | AC-1. 옮긴 변경의 테스트가 기대값의 변경 없이 통과한다 |
| 5 | `FamilyService`를 `FamilyService`, `FamilyMemberService`, `InviteCodeService`로 나눈다 | AC-1, AC-5. 서비스 테스트가 기대값의 변경 없이 통과한다 |
| 6 | `FamilyController`와 `FamilyControllerDocs`를 같은 셋으로 나눈다 | AC-1, AC-2. 컨트롤러 테스트가 경로와 기대값의 변경 없이 통과한다 |
| 7 | `.claude/rules/conventions.md`에 크기의 기준을 적는다 (승인 ①의 문서와 함께 고쳤다) | AC-6 |
| 8 | `./gradlew build`를 실행한다 | AC-7 |

새로 확인하는 동작은 없다. 테스트는 확인하는 클래스를 따라 옮기고, 지우거나 합치지 않는다.

### 옮기는 테스트
| 지금 | 옮길 곳 |
|---|---|
| `FamilyReaderTest`의 구성원, 구성원의 ID, 차단된 회원의 조회 | `FamilyMemberReaderTest` |
| `FamilyReaderTest`의 초대를 확인할 때 구성원인지 보는 둘 | `FamilyMemberReaderTest`. `findInvitedFamily`의 `joined`로 확인한다. 기대값은 그대로다 |
| `FamilyServiceMemberListTest`의 둘 | `FamilyMemberReaderTest`. 목록의 조립과 구성원의 확인을 구현 계층이 하기 때문이다 |
| `FamilyManagerTest`의 참여, 내보내기, 차단 해제, 안내 확인 | `FamilyMemberManagerTest` |
| `FamilyServiceJoinTest`의 참여 | `FamilyMemberServiceJoinTest` |
| `FamilyServiceJoinTest`의 코드 확인, `FamilyServiceInviteCodeTest` | `InviteCodeServiceTest` |
| `FamilyServiceRemovalTest` | `FamilyMemberServiceRemovalTest` |
| `FamilyControllerTest`의 구성원 목록, `FamilyControllerJoinTest`의 참여, `FamilyControllerRemovalTest` | `FamilyMemberControllerTest` |
| `FamilyControllerInviteCodeTest`, `FamilyControllerJoinTest`의 코드 확인 | `InviteCodeControllerTest` |

가족에 참여시키거나 내보내는 준비를 하는 `member`와 `notification`의 테스트는 `FamilyMemberManager`를 쓴다.

## 구조
### 구현 계층
| 클래스 | 공개 메서드 | 의존 |
|---|---|---|
| `FamilyReader` (6개) | `findJoinedBy`, `findWithRemovalNotice`, `find`, `findInTurn`, `findByMember`, `findByLeader` | `FamilyRepository` |
| `FamilyMemberReader` (5개, 새로 만듦) | `findMembers`, `findMemberIds`, `findBannedMembers`, `findWithMembers`, `findInvitedFamily` | `FamilyMemberRepository`, `FamilyReader`, `FamilyValidator` |
| `FamilyManager` (4개) | `create`, `rename`, `leaveAll`, `delete` | `FamilyRepository`, `FamilyMemberRepository`, `FamilyReader` |
| `FamilyMemberManager` (4개, 새로 만듦) | `join`, `remove`, `unban`, `confirmRemovalNotice` | `FamilyMemberRepository`, `FamilyReader`, `FamilyValidator` |

- `FamilyReader`는 가족을, `FamilyMemberReader`는 구성원을 읽는다. 가족만 돌려주는 조회는 조건이 구성원이어도 `FamilyReader`에 있다.
- `findWithMembers(familyId, memberId)`: `familyReader.findByMember` → 구성원 조회 → `FamilyWithMembers`
- `findInvitedFamily(familyId, memberId)`: `familyReader.find` → 차단과 구성원 확인 → `InvitedFamily`
- `findBannedMembers(familyId, memberId)`: `familyValidator.validateLeader` → 차단된 회원 조회. `FamilyMemberReader`에서는 `FamilyValidator`를 불러도 순환이 없다.
- `leaveAll`은 가족장을 넘기고 혼자인 가족을 삭제하는 가족의 행위라 `FamilyManager`에 남는다.
- `FamilyValidator`, `InviteCodeReader`, `InviteCodeManager`, `InviteCodeVerifier`는 바뀌지 않는다.

### 서비스의 호출 순서
| 서비스 | 유스케이스 | 순서 |
|---|---|---|
| `FamilyService` (4개) | `createFamily`, `renameFamily` | `familyManager`의 메서드 하나 |
| | `findFamilies` | `familyReader.findJoinedBy` |
| | `deleteFamily` | `familyManager.delete` → `inviteCodeManager.delete` |
| `FamilyMemberService` (7개, 새로 만듦) | `findMembers` | `familyMemberReader.findWithMembers` |
| | `joinFamily` | `inviteCodeVerifier.verifyForJoin` → `familyMemberManager.join` |
| | `removeMember`, `unbanMember`, `confirmRemovalNotice` | `familyMemberManager`의 메서드 하나 |
| | `findBannedMembers` | `familyMemberReader.findBannedMembers` |
| | `findRemovalNotices` | `familyReader.findWithRemovalNotice` |
| `InviteCodeService` (3개, 새로 만듦) | `issueInviteCode` | `inviteCodeManager.issue` |
| | `findInviteCode` | `inviteCodeReader.findUsable` |
| | `findInvitedFamily` | `inviteCodeVerifier.verify` → `familyMemberReader.findInvitedFamily` |

서비스끼리는 부르지 않는다. 로그의 클래스 이름은 옮긴 서비스의 이름으로 바뀐다.

### 표현 계층
`FamilyController`, `FamilyMemberController`, `InviteCodeController`가 같은 이름의 서비스 하나씩에 의존하고, 짝인 `XxxControllerDocs`를 상속한다. 메서드의 이름은 서비스와 같다.

### 트랜잭션과 DTO
서비스는 트랜잭션을 열지 않는다. 매니저의 메서드는 지금처럼 스스로 연다. 입력 DTO, 결과 DTO, 요청 DTO, 응답 DTO는 바뀌지 않는다.
