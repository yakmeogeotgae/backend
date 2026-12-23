# Plan: 가족, 반려동물, 약, 복용 시각의 개수 상한

- 상태: 승인
- spec: `docs/spec/297-count-limit.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 반려동물 등록과 되돌리기가 가족의 반려동물 수를 확인한다 | `PetManagerTest`: AC-1(5마리와 6마리의 경계. 별로 보낸 것, 삭제한 것, 다른 가족의 것을 함께 넣는다), AC-2 |
| 2 | 가족 만들기와 참여가 회원이 속한 가족 수를 확인한다 | `FamilyManagerTest`: AC-3(4개와 5개의 경계. 만든 가족, 참여한 가족, 내보내진 가족을 함께 넣는다). `FamilyMemberManagerTest`: AC-4, AC-5, AC-6 |
| 3 | 약 등록이 가족의 약 수를 확인한다 | `MedicineManagerTest`: AC-7(49개와 50개의 경계. 삭제한 약과 다른 가족의 약을 함께 넣는다) |
| 4 | 처방 걸기와 수정이 복용 시각 수를 확인한다 | `PrescriptionTest`: AC-8(10개와 11개의 경계) |
| 5 | 기기 토큰 등록이 길이를 확인한다 | `DeviceTokenTest`(새 테스트 클래스): AC-9의 경계(500자와 501자). `DeviceTokenManagerTest`: AC-9의 있던 등록이 그대로인 것 |
| 6 | API 문서(`XxxControllerDocs`)와 요청 DTO의 `@Schema`에 더한 오류와 상한을 적는다 | 읽어서 확인한다 |

표현 계층의 테스트는 더하지 않는다. 새 오류는 공통 처리기를 지나고, 같은 모양의 오류(예: `PET_NAME_DUPLICATED`)도 구현 계층에서만 확인한다.

기존 테스트가 상한보다 많은 데이터를 API나 `Manager`로 만들어 실패하면, 고치기 전에 어느 테스트인지 알린다.

## 구조
새 클래스와 새 DTO는 없다. 서비스의 호출 순서는 바뀌지 않는다.

### 새 공개 메서드
| 이름 | 하는 일 |
|---|---|
| `FamilyValidator.validateFamilyLimit(memberId)` | 회원이 속한 가족이 5개 이상이면 `FAMILY_LIMIT_REACHED`로 거절한다. `FamilyManager.create()`와 `FamilyMemberManager.join()`이 부른다. 두 곳이 같은 규칙을 써서 공개 메서드로 둔다 |
| `PetRepository.countByFamilyIdAndStatusAndLifeStatus`, `MedicineRepository.countByFamilyIdAndStatus`, `FamilyMemberRepository.countByMemberIdAndStatus` | 삭제하지 않은 것의 수를 센다 |

### 확인하는 곳
- `PetManager.register()`, `PetManager.bringBack()`: 비공개 메서드 하나로 가족의 함께 있는 반려동물 수를 확인한다. `bringBack()`은 별로 보낸 반려동물을 찾은 다음에 확인한다. 없는 반려동물은 지금처럼 404다
- `FamilyManager.create()`: 가족을 저장하기 전에 `validateFamilyLimit(memberId)`를 부른다. `FamilyValidator`를 새로 의존한다
- `FamilyMemberManager.join()`: 이미 구성원이면 확인하지 않고 지금처럼 가족을 돌려준다. 그 밖에는 저장하거나 다시 참여하기 전에 `validateFamilyLimit(memberId)`를 부른다
- `MedicineManager.register()`: 저장하기 전에 가족의 약 수를 확인한다
- `Prescription`: 걸기와 수정이 함께 쓰는 비공개 메서드 `validateDoseTimes`에서 확인한다
- `DeviceToken.register()`: `fcmToken`의 길이를 확인하고 `CustomException.validation("deviceToken", …)`을 던진다. `DeviceTokenManager.register()`의 트랜잭션이 되돌아가 있던 등록이 남는다
- `DeviceToken.fcmToken`의 `@Column`에 `length = 500`을 적는다. H2의 스키마는 적지 않으면 255자다. 운영의 컬럼은 `TEXT`라 마이그레이션은 없다

### 트랜잭션
바뀌지 않는다. 동시에 온 요청을 막는 잠금은 두지 않는다(담당자 결정).
