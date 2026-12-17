# Plan: 가족 권한 확인의 위치 정리

- 상태: 승인
- spec: `docs/spec/210-family-permission-check.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `Family.validateLeader(memberId)`를 더한다 | AC-2. 도메인 단위 테스트: 가족장이 아닌 회원이면 권한이 없다고 거절한다 (R-FAMILY-8) |
| 2 | `FamilyReader.findAsMember`를 `findByMember`로, `findForLeader`를 `findByLeader`로 바꾼다. `findByLeader`는 `findByMember`로 읽고 `validateLeader`를 부른다. 쓰는 곳이 없어진 `existsMember`와 그 저장소 메서드를 지운다 | AC-1, AC-2, AC-3. `FamilyReaderTest`의 거절 테스트 7개가 기대값의 변경 없이 통과한다 |
| 3 | `FamilyValidator`를 만들고 `PetService`, `MedicineService`, `PrescriptionService`, `DoseService`, `NudgeService`가 쓴다. 서비스는 받은 `familyId`를 그대로 넘긴다 | AC-1, AC-2, AC-3, AC-5. 서비스 테스트의 거절 테스트가 기대값의 변경 없이 통과한다 |
| 4 | `FamilyManager`의 `rename`, `delete`, `remove`, `unban`과 `InviteCodeManager.issue`가 요청한 회원의 ID를 받아 안에서 가족장인지 확인한다. `FamilyReader.findBannedMembers`와 `InviteCodeReader.findUsable`도 같다 | AC-2, AC-3, AC-5, AC-6. `FamilyServiceManageTest`, `FamilyServiceRemovalTest`, `FamilyServiceInviteCodeTest`의 거절 테스트가 기대값의 변경 없이 통과한다 |
| 5 | `FamilyManager.join`이 가족을 찾아 돌려준다 | AC-4. `FamilyServiceJoinTest`가 기대값의 변경 없이 통과한다 |
| 6 | `./gradlew build`를 실행한다 | AC-7 |

새 테스트는 작업 1의 하나다. `FamilyValidator`는 `FamilyReader`의 조회를 부르기만 해 테스트를 따로 두지 않는다.

### 고치는 테스트
`FamilyFixture.saveFamily`는 가족장의 구성원 기록을 만들지 않는다. 구현 계층이 가족장인지 확인하면 이 준비로는 그 메서드를 부르지 못한다.

- 매니저를 직접 부르는 테스트(`FamilyManagerTest`, `InviteCodeManagerTest`, `WithdrawalManagerTest`, `DoseManagerTest`, `PetServiceTest`, `DoseGivenNotifierTest`)와 위의 조회 둘을 직접 부르는 테스트(`FamilyReaderTest`, `InviteCodeReaderTest`)는 가족장의 ID를 넘긴다. 구성원 기록이 없는 준비는 `FamilyFixture.createFamily`로 바꾼다.
- `FamilyManagerTest`에서 구성원 기록 전체를 보던 확인은 대상 회원의 기록만 본다. 가족장의 기록이 함께 있기 때문이다. 대상 회원의 기록이 하나인 것과 그 상태의 기대값은 그대로다.
- `InviteCodeManagerTest`가 직접 만드는 매니저에는 `FamilyValidator`를 넘긴다.

## 구조
인자의 순서는 지금처럼 `familyId`, `memberId`다. `memberId`는 요청한 회원이고, `targetMemberId`는 내보내거나 차단을 푸는 대상이다.

### 구현 계층
| 클래스 | 메서드 | 하는 일 |
|---|---|---|
| `FamilyReader` | `findByMember(familyId, memberId)` | 구성원의 가족을 찾는다. 없으면 404 |
| | `findByLeader(familyId, memberId)` | `findByMember` → `family.validateLeader(memberId)`. 가족장이 아니면 403 |
| | `findBannedMembers(familyId, memberId)` | `findByLeader` → 차단된 회원 조회 |
| `FamilyValidator` (새로 만듦) | `validateMember(familyId, memberId)` | `familyReader.findByMember`를 부른다. 돌려주는 값이 없다 |
| | `validateLeader(familyId, memberId)` | `familyReader.findByLeader`를 부른다. 돌려주는 값이 없다 |
| `FamilyManager` | `rename(familyId, memberId, name)` | `findByLeader` → 이름 변경 |
| | `delete(familyId, memberId)` | `findByLeader` → 구성원 조회 → 삭제 |
| | `remove(familyId, memberId, targetMemberId)` | `findByLeader` → 내보내기 |
| | `unban(familyId, memberId, targetMemberId)` | `familyValidator.validateLeader` → 차단 해제 |
| | `join(familyId, memberId)` | `find` → 참여 → `Family`를 돌려준다 |
| `InviteCodeManager` | `issue(familyId, memberId)` | `familyValidator.validateLeader` → 발급 |
| `InviteCodeReader` | `findUsable(familyId, memberId)` | `familyValidator.validateLeader` → 쓸 수 있는 코드 조회 |

### 서비스의 호출 순서
| 서비스 | 유스케이스 | 순서 |
|---|---|---|
| `FamilyService` | `findMembers` | `familyReader.findByMember` → `familyReader.findMembers` |
| | `renameFamily`, `removeMember`, `unbanMember`, `issueInviteCode` | 매니저의 메서드 하나 |
| | `deleteFamily` | `familyManager.delete` → `inviteCodeManager.delete` |
| | `findBannedMembers`, `findInviteCode` | 리더의 메서드 하나 |
| | `joinFamily` | `inviteCodeVerifier.verifyForJoin` → `familyManager.join` |
| `PetService`, `MedicineService`, `PrescriptionService`, `DoseService`, `NudgeService` | 모두 | `familyValidator.validateMember`나 `validateLeader` → 지금의 순서 그대로 |

가족 도메인은 구현 계층이 확인하고, `FamilyService`는 `FamilyValidator`에 의존하지 않는다. 다른 도메인의 다섯 서비스는 `FamilyReader` 대신 `FamilyValidator`에 의존하고 확인 한 줄을 직접 부른다.

### 트랜잭션과 DTO
`recordDose`는 서비스가 트랜잭션을 열고, 매니저의 메서드는 스스로 연다. `deleteFamily`는 서비스의 트랜잭션을 없애, 초대 코드를 지우지 못해도 가족의 삭제를 되돌리지 않는다. 남은 초대 코드로는 삭제된 가족을 찾지 못해 참여하지 못한다. 가족을 바꾸는 일의 가족장 확인은 매니저의 트랜잭션 안으로 들어간다. 입력 DTO와 응답 DTO는 바뀌지 않는다.
