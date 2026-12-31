# Plan: 삭제한 가족의 기록 파기

- 상태: 승인
- spec: `docs/spec/284-purge-deleted-family.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 마이그레이션: 인덱스 3개와 이미 삭제한 가족의 행 지우기 | 임시 PostgreSQL 18에 지금의 스키마와 행(삭제한 가족, 안내가 남은 삭제한 가족, 탈퇴한 회원의 안내만 남은 삭제한 가족, 삭제하지 않은 가족)을 넣고 실행해 spec의 "데이터 변경"을 확인한다. 결과는 승인 ②의 보고에 적는다. 빈 DB의 적용은 CI가 확인한다 |
| 2 | 가족 삭제와 혼자인 가족장의 탈퇴가 딸린 행을 지운다 | `FamilyServiceManageTest`: AC-1과 AC-3을 테스트 하나로 확인한다. `WithdrawalManagerTest`: AC-2. 같은 코드를 지나므로 딸린 행은 반려동물과 초대 코드로 확인한다. `FamilyManagerTest`: AC-4 |
| 3 | 안내가 끝나면 남은 행을 지운다 | `FamilyMemberManagerTest`: AC-5, AC-8. `WithdrawalManagerTest`: AC-7. 동시 요청 테스트: AC-6 |
| 4 | 복용 생성이 처방을 잠그고 읽는다 | 동시 요청 테스트: AC-9 |
| 5 | API 문서의 "가족 삭제" 설명 | 읽어서 확인한다 |
| 6 | 마지막 안내가 없어질 때 딸린 행을 다시 지운다 | `FamilyMemberManagerTest`: AC-10 |
| 7 | 복용 생성이 잠금 때문에 끊기면 한 번 다시 실행한다 | `DoseSchedulerTest`: AC-11. 서로를 기다리는 상황은 임시 PostgreSQL 18에서 한 번 재현해 다시 실행되는 것을 확인하고, 결과를 승인 ②의 보고에 적는다 |
| 8 | 내보내기와 차단 해제가 구성원의 행을 잠그고 읽는다 | 동시 요청 테스트: AC-12. 내보내기와 차단 해제를 하나씩 |
| 9 | 복용 생성과 알림의 조회에서 삭제한 가족을 빼는 조건을 지운다 | 기존 테스트가 통과한다 |

지우는 순서가 틀리면 외래 키가 거절한다. 로컬의 H2 스키마에는 외래 키가 없어 순서는 CI의 PostgreSQL이 확인한다(ADR-0004). push 전에 임시 PostgreSQL 18로도 관련 테스트를 돌린다.

아래 기존 테스트는 삭제한 가족의 행이 삭제 상태로 남는 것을 확인한다. spec이 바뀌어 행이 없는 것을 확인하게 고친다.
- `FamilyServiceManageTest`: 혼자인 가족의 삭제
- `FamilyManagerTest`: `delete`, `leaveAll`(돌려주는 값도 없어진다)
- `WithdrawalManagerTest`: 혼자인 가족의 삭제

삭제한 가족의 처방은 이제 만들 수 없어, `DoseManagerTest`와 `DoseReaderTest`에서 그 데이터를 뺀다(담당자 결정).

## 구조
새 DTO는 없다.

### 호출 순서
- `FamilyService.deleteFamily()`: `FamilyManager.delete()`만 부른다. 초대 코드도 그 안에서 지운다
- `FamilyManager.delete()`: 가족을 삭제 상태로 바꾸고 `FamilyEraser.erase(familyId)`를 부른다
- `FamilyManager.leaveAll()`: 삭제한 가족마다 `FamilyEraser.erase(familyId)`를 부른다. 돌려주는 값을 없앤다
- `FamilyMemberManager.confirmRemovalNotice()`: 구성원의 행을 잠그고 읽어 안내를 없애고 `FamilyEraser.erase(familyId)`를 부른다. 같은 안내의 확인이 겹치면 뒤의 요청은 404다
- `FamilyMemberManager.remove()`, `unban()`: 구성원의 행을 잠그고 읽는다. 잠그는 이유는 AC-12다
- `WithdrawalManager.withdraw()`: 회원 탈퇴 → `FamilyManager.leaveAll()` → `FamilyMemberManager.confirmAllRemovalNotices(memberId)` → 토큰 해지 → 소셜 계정 연결 해제. `InviteCodeManager`는 부르지 않는다
- `DoseManager.scheduleToday()`: `PrescriptionReader.findToSchedule(date)`로 처방을 잠그고 읽는다. 나머지는 그대로다
- `DoseScheduler.scheduleToday()`: 잠금 때문에 실패하면(`PessimisticLockingFailureException`) `DoseManager.scheduleToday()`를 한 번 더 부른다. 두 번째도 실패하면 지금처럼 예외가 로그에 남는다

### 새 클래스와 새 공개 메서드
| 이름 | 하는 일 |
|---|---|
| `FamilyDeleted` (`family/domain`, 이벤트) | 가족 id를 가진다 |
| `FamilyEraser.erase(familyId)` (`family/implement`) | 가족의 행을 잠그고 읽는다. 삭제하지 않은 가족이면 아무것도 하지 않는다. `FamilyDeleted`를 발행하고, 초대 코드와 안내가 없는 구성원의 행을 지우고, 남은 구성원의 행이 없으면 가족의 행을 지운다. 잠그는 이유는 AC-6이다. 삭제와 안내의 확인이 겹쳐도 되게 삭제 상태와 관계없이 잠근다 |
| `FamilyMemberManager.confirmAllRemovalNotices(memberId)` | 그 회원의 남은 안내를 모두 없애고, 가족마다 `erase`를 부른다 |
| `NudgeManager.eraseAllOfFamily(familyDeleted)` | `@Order(1)`. 잔소리를 받는 사람, 잔소리의 행을 지운다 |
| `MedicationEraser.eraseAllOfFamily(familyDeleted)` (`medication/implement`) | `@Order(2)`. 기록, 복용, 복용 시각, 처방, 약의 행을 이 순서로 지운다 |
| `PetManager.eraseAllOfFamily(familyDeleted)` | `@Order(3)`. 반려동물의 행을 지운다 |
| `PrescriptionReader.findToSchedule(date)` | `findDoseDay`의 이름을 바꾸고 쓰기 잠금으로 읽는다. 리포지토리의 `findByProgressStatus`는 `findForUpdateByProgressStatus`가 된다 |

- `erase`는 행을 지우는 것, `delete`는 삭제 상태로 바꾸는 것이다. 이미 있는 `InviteCodeManager.delete`는 이름을 바꾸지 않고, 행을 지운다.
- 잔소리는 복용을, 처방은 반려동물과 약을 외래 키로 가리켜 `@Order`의 순서대로 지운다.
- 행은 리포지토리마다 가족 id를 받는 삭제 쿼리(`deleteAllByFamilyId`) 하나로 지운다. 행을 읽어 하나씩 지우지 않는다.

### 트랜잭션
- 이벤트를 받는 메서드는 발행한 트랜잭션 안에서 실행된다. 하나라도 실패하면 가족의 삭제와 탈퇴가 모두 되돌아간다.
- `FamilyEraser.erase`, `confirmAllRemovalNotices`, 이벤트를 받는 메서드에 `@Transactional`을 선언한다.
