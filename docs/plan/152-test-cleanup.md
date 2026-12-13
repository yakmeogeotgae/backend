# Plan: 중복 테스트와 반복 도우미 정리

- 상태: 승인
- spec: `docs/spec/152-test-cleanup.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `.claude/rules/testing.md`를 고침 | AC-2 |
| 2 | "지우는 테스트"를 지움. 지우기 전에 "남는 확인"과 본문을 대조하고, 남는 테스트가 확인하지 않는 것이 있으면 지우지 않고 PR에 이유를 적음 | AC-3, AC-4 |
| 3 | 잠금을 하나씩 임시로 빼고, 남는 동시성 테스트가 실패하는지 확인한 뒤 되돌림 | AC-3 |
| 4 | "합치는 테스트"를 합침 | AC-3 |
| 5 | 도우미를 모으고 지운 테스트만 쓰던 코드를 지움 | AC-5 |
| 6 | 전체 빌드 | AC-1 |

## 지우는 테스트
| 파일 | 지우는 것 | 남는 확인 |
|---|---|---|
| `MedicineServiceTest` | 가족장의 약 등록, 수정 성공 | 가족장이 아닌 구성원의 성공 |
| `PrescriptionServiceTest` | 가족장의 처방 걸기, 수정, 종료, 삭제 성공 | 가족장이 아닌 구성원의 성공. 걸기와 수정의 복용 시각 단정을 옮긴다 |
| `PetServiceTest` | 가족장의 반려동물 등록, 수정 성공 | 가족장이 아닌 구성원의 성공 |
| `FamilyManagerTest` | 다른 구성원이 있는 가족의 삭제 거절, 차단된 회원의 참여 거절 | `FamilyTest`, `FamilyMemberTest`, `FamilyServiceManageTest` |
| `FamilyReaderTest` | 삭제한 가족의 가족장이 관리할 가족 찾기 | 같은 파일의 "삭제된 가족" |
| `MedicineControllerTest` | 약 이름 중복, 처방한 약의 수정 | `MedicineManagerTest`, `ApiResponseTest` |
| `PrescriptionControllerTest` | 진행 중인 처방 | `PrescriptionManagerTest`, `ApiResponseTest` |
| `PetControllerTest` | 반려동물 이름 중복, 빈 목록 | `PetManagerTest`, `ApiResponseTest`, `PetReaderTest` |
| `MemberControllerTest` | 다음 가족장을 골라야 하는 탈퇴 | `WithdrawalManagerTest`, `ApiResponseTest` |
| `PetTest` | 등록, 수정 | `PetManagerTest`. `R-PET-1`은 `PetControllerTest`의 종류 거절에 옮긴다 |
| `MedicineTest` | 등록 | `MedicineManagerTest`, `DoseTimeTest`. `R-MED-4`를 `MedicineControllerTest`의 단위 거절에도 적는다 |
| `PrescriptionTest` | 걸기 | `PrescriptionManagerTest` |
| `FamilyTest` | 만들기, 이름 바꾸기 | `FamilyManagerTest` |
| `MemberTest` | 가입 | `MemberServiceTest` |
| `FlywaySettingsTest` | 빈 DB 적용 | CI의 마이그레이션 확인. 클래스 설명도 고친다 |
| `ApiConventionTest` | 응답의 `Map` | 같은 파일의 "값이 없는 필드". `/samples/map`도 지운다 |
| `AuthServiceTokenConcurrencyTest` | 순서를 정하지 않은 재발급과 로그아웃 | 같은 파일의 순서를 정한 둘 |

티켓이 지우라고 적었지만 남기는 것:
- `FamilyManagerTest`의 가족장 내보내기 거절: 구현 계층이 가족장 확인을 부르는지 보는 테스트가 이것뿐이다.
- `MemberTest`의 같은 값 변경: 18:AC-3을 확인하는 테스트가 이것뿐이다.

## 합치는 테스트
`PrescriptionControllerTest`의 처방 걸기에서 반복 방식 거절과 요일 거절을 매개변수화 테스트 하나로 합친다.

## 도우미
같은 일을 하는 것만 모은다. 거절 확인은 기대하는 오류 코드를 호출하는 곳에 적는다. 회원 찾기는 모으지 않는다.

| 둘 곳 | 도우미 |
|---|---|
| `shared/Rejections` | 거절 확인 (`assertRejected…`, `assertNotFound`, `assertUnauthenticated`) |
| `member/fixture/MemberFixture` | 회원 저장 |
| `family/fixture/FamilyFixture` | 가족 저장, 가족 만들기 |
| `pet/fixture/PetFixture` | 반려동물 저장 |
| `medication/fixture/MedicineFixture` | 약 저장 |
| `medication/fixture/PrescriptionFixture` | 처방 저장 |

## 구조
제품 코드의 클래스는 만들지 않는다. 새로 만드는 테스트 클래스는 `shared/Rejections` 하나다. 저장 도우미는 Fixture의 정적 메서드이고, 저장소(가족 만들기는 `FamilyManager`)를 인자로 받는다.
