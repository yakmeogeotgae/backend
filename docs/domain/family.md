# 가족 (family)

- 상태: 승인

## 용어
| 한국어 | 영어 | 뜻 |
|---|---|---|
| 가족 | `Family` | 반려동물을 함께 돌보는 회원의 모임 |
| 구성원 | `FamilyMember` | 가족에 속한 회원 |
| 가족장 | `leader` | 가족을 관리하는 구성원 |
| 초대 코드 | `InviteCode` | 가족에 참여할 때 쓰는 코드 |
| 차단 | `banned` | 내보낸 사람이 그 가족에 다시 참여하지 못하는 상태 |
| 내보내짐 안내 | `removalNoticePending` | 내보내진 회원에게 그 사실을 알려 주는 것 |
| 초대 코드 입력 제한 | `InviteAttemptLimit` | 초대 코드를 여러 번 틀린 회원의 입력을 잠시 막는 것 |
| 틀린 입력 | `FailedAttempt` | 확인하거나 참여하려는 가족의 쓸 수 있는 초대 코드가 아닌 코드를 입력한 것. 차단된 회원이나 구성원이 그 가족의 쓸 수 있는 코드를 입력한 것은 아니다 |

## 관계
- 회원은 여러 가족에 속하고, 가족은 여러 구성원을 가진다 (FAM-3 여러 가족).
- 속한 가족이 없는 회원이 있다 (FAM-19 속한 가족이 없을 때).
- 가족 하나는 차단을 여러 개 가진다.
- 가족 하나는 내보내짐 안내를 여러 개 가진다.
- 초대 코드는 가족 하나에 속하고, 가족 하나는 초대 코드를 많아야 하나 가진다.
- 초대 코드 입력 제한은 회원 한 명에 속하고, 회원 한 명은 초대 코드 입력 제한을 많아야 하나 가진다.

## 애그리거트
### 가족 (`Family`, 루트: 가족)
#### 속성
- 가족 이름 (`name`): 값 객체 `FamilyName` (R-FAMILY-6)
- 가족장 id (`leaderId`) (R-FAMILY-1)
- 구성원 (`FamilyMember`): 가족의 엔티티

#### 행위
- 만들기 (`create`): 만든 회원이 구성원이자 가족장이 된다 (R-FAMILY-1, R-FAMILY-6, R-FAMILY-13)
- 이름 변경 (`rename`) (R-FAMILY-6, R-FAMILY-8)
- 탈퇴하는 구성원 빼기 (`leave`): 차단과 내보내짐 안내를 남기지 않는다. 가족장이 탈퇴하면 다른 구성원 중 한 명이 다음 가족장이 되고, 혼자인 가족은 삭제한다 (R-FAMILY-1, R-FAMILY-7, R-FAMILY-12)
- 삭제 (`delete`): 구성원도 함께 삭제한다 (R-FAMILY-7, R-FAMILY-8, R-FAMILY-10, R-FAMILY-12)

#### 규칙
- R-FAMILY-1: 가족의 가족장은 한 명이고, 가족장은 그 가족의 구성원이다. 가족장은 자신을 내보내지 못한다 (FAM-8 가족장, FAM-22 가족장의 탈퇴, FAM-14 구성원 내보내기)
- R-FAMILY-2: 회원 한 명은 한 가족의 구성원으로 한 번만 있다 (FAM-13 참여 확인)
- R-FAMILY-3: 차단된 회원은 그 가족의 구성원이 아니고, 차단이 풀리기 전에는 참여하지 못한다 (FAM-14 구성원 내보내기, FAM-15 차단 해제)
- R-FAMILY-6: 가족 이름은 가족 이름의 규칙을 지킨다 (FAM-10 가족 이름)
- R-FAMILY-7: 다른 구성원이 있는 가족은 삭제하지 않는다 (FAM-16 가족 삭제)
- R-FAMILY-8: 가족을 관리하는 일은 가족장만 한다 (FAM-9 가족장만 하는 일)
- R-FAMILY-10: 내보내짐 안내는 내보내진 회원이 확인하거나 그 가족에 다시 참여하거나 탈퇴할 때까지 남는다. 차단을 풀거나 가족을 삭제해도 남는다 (NOTI-6 내보내진 사람 안내, 담당자 결정)
- R-FAMILY-12: 삭제한 가족의 가족 이름, 구성원, 차단, 초대 코드, 반려동물, 약, 처방, 복용, 기록, 잔소리는 남지 않는다. 삭제 상태인 것도 남지 않고, 하나씩 삭제할 때의 제한(R-PET-5, R-MED-3, R-MED-10)은 따르지 않는다. 남은 내보내짐 안내가 있는 경우에는 그 안내와 가족 이름이 마지막 안내가 없어질 때까지 남는다 (FAM-16 가족 삭제, FAM-22 가족장의 탈퇴, NOTI-6 내보내진 사람 안내, 담당자 결정)
- R-FAMILY-13: 회원 한 명이 속하는 가족은 정한 수 이하다 (FAM-3 여러 가족)

### 구성원 (`FamilyMember`, 가족의 엔티티)
#### 속성
- 가족 id (`familyId`)
- 회원 id (`memberId`) (R-FAMILY-2)
- 차단 (`banned`) (R-FAMILY-3)
- 내보내짐 안내 (`removalNoticePending`) (R-FAMILY-10)

#### 행위
- 참여 (`join`) (R-FAMILY-2, R-FAMILY-3, R-FAMILY-13)
- 다시 참여 (`rejoin`) (R-FAMILY-2, R-FAMILY-3, R-FAMILY-10, R-FAMILY-13)
- 내보내기 (`remove`): 차단하고 내보내짐 안내를 남긴다 (R-FAMILY-1, R-FAMILY-3, R-FAMILY-8, R-FAMILY-10)
- 차단 해제 (`unban`) (R-FAMILY-3, R-FAMILY-8, R-FAMILY-10)
- 내보내짐 안내 확인 (`confirmRemovalNotice`) (R-FAMILY-10, R-FAMILY-12)

### 초대 코드 (`InviteCode`, 루트: 초대 코드)
#### 속성
- 가족 id (`familyId`) (R-FAMILY-4)
- 코드 (`code`): 참여할 때 입력하는 문자열 (R-FAMILY-9)
- 만료 시각 (`expiresAt`): 발급한 시각에 유효 기간을 더한 시각 (R-FAMILY-5)

#### 행위
- 발급 (`issue`) (R-FAMILY-5, R-FAMILY-9)
- 다시 발급 (`reissue`): 코드와 만료 시각을 바꾼다. 이전 코드는 남지 않는다 (R-FAMILY-4, R-FAMILY-5, R-FAMILY-9)

#### 규칙
- R-FAMILY-4: 가족 하나에서 쓸 수 있는 초대 코드는 많아야 하나다 (FAM-12 초대 코드 만들기)
- R-FAMILY-5: 만료 시각이 된 순간부터 그 초대 코드로는 참여하지 못한다 (FAM-5 초대 코드 유효 기간, 담당자 결정)
- R-FAMILY-9: 서로 다른 가족의 초대 코드는 같지 않다 (FAM-4 초대 코드, 담당자 결정)

### 초대 코드 입력 제한 (`InviteAttemptLimit`, 루트: 초대 코드 입력 제한)
#### 속성
- 회원 id (`memberId`)
- 틀린 입력 (`FailedAttempt`): 초대 코드 입력 제한의 엔티티
- 풀리는 시각 (`blockedUntil`): 다시 입력할 수 있게 되는 시각. 제한에 걸린 적이 없으면 없다 (R-FAMILY-11)

#### 행위
- 틀린 입력 기록 (`recordFailedAttempt`) (R-FAMILY-11)
- 입력 확인 (`validateAllowed`) (R-FAMILY-11)

#### 규칙
- R-FAMILY-11: 최근의 정한 시간 안에 틀린 입력이 정한 횟수가 된 회원은 풀리는 시각 전에는 초대 코드를 입력하지 못한다. 틀린 입력은 정한 시간이 된 순간부터 세지 않고, 회원은 풀리는 시각이 된 순간부터 입력한다 (FAM-21 초대 코드 입력 제한, 담당자 결정)

### 틀린 입력 (`FailedAttempt`, 초대 코드 입력 제한의 엔티티)
#### 속성
- 입력 제한 id (`inviteAttemptLimitId`)
- 틀린 입력의 시각 (`failedAt`)
