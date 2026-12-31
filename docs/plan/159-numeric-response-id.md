# Plan: 응답의 식별자를 숫자로 변경

- 상태: 승인
- spec: `docs/spec/159-numeric-response-id.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `MemberResponse`, `FamilyMemberResponse`, `BannedMemberResponse`의 `id`를 `Long`으로 | AC-1: 가입, 내 정보, 프로필 변경, 구성원 목록, 차단 목록의 컨트롤러 테스트가 숫자를 확인한다. 차단 목록은 `id`의 확인을 기존 테스트에 더한다 |
| 2 | `FamilyResponse`, `InvitedFamilyResponse`의 `id`와 `RemovalNoticeResponse`의 `familyId`를 `Long`으로 | AC-2: 가족 생성, 목록, 참여, 초대 코드 조회, 내보냄 알림의 컨트롤러 테스트가 숫자를 확인한다. 이름 변경은 가족 생성과 같은 DTO라 더하지 않는다 |
| 3 | `PetResponse`의 `id`를 `Long`으로 | AC-3: 반려동물 컨트롤러 테스트가 숫자를 확인한다 |
| 4 | `MedicineResponse`의 `id`를 `Long`으로 | AC-4: 약 컨트롤러 테스트가 숫자를 확인한다 |
| 5 | `FamilyJourneyE2ETest`의 식별자 타입 맞추기 | AC-1~AC-4: 여정이 통과한다 |
| 6 | `api-design.md`의 식별자 타입 규칙 삭제 | 문서. 테스트 없음 |

## 구조
새 클래스는 없다. 응답 DTO의 필드 타입과 정적 팩토리 메서드의 `toString()` 호출만 바꾼다. 서비스, 트랜잭션, 요청 DTO는 바꾸지 않는다.
