# Spec: DTO를 도메인의 dto 패키지로 모음

- 상태: 승인
- 관련: ADR-0024, ADR-0017, ADR-0010, `docs/architecture.md`의 "DTO" (기획 없음)

## 목표
계층마다 흩어진 DTO를 `{도메인}/dto`에 쓰임별로 모은다. API의 요청과 응답은 그대로다.

## 범위
- 할 것:
  - 아래 "옮기는 DTO" 64개를 `{도메인}/dto`의 하위 패키지로 옮긴다
  - `DoseDetail`을 `DoseWithRecord`로, `PrescriptionDetail`을 `PrescriptionWithMedicine`으로 바꾼다
  - 필드가 같은 응답 DTO 4개를 없애고 결과 DTO를 그대로 응답한다
    - `LoginResponse`, `ReissueResponse` → `TokenResponse`
    - `DoseMarkResponse` → `DailyDoseMark`
    - `DoseRecordResponse` → `DoseRecordSummary`
  - 구조 검사의 `input` 규칙을 `dto` 규칙으로 바꾼다
  - 구조 검사가 외부 연동 계층의 `result` 참조를 허용하고, 구현 계층의 record 참조를 막는다
  - ADR-0024를 쓰고 ADR-0010, `docs/architecture.md`, `.claude/rules/conventions.md`, `.claude/rules/testing.md`, `.claude/agents/code-reviewer.md`에 반영한다
- 안 할 것:
  - `DoseDetail`과 `PrescriptionDetail`이 아닌 DTO의 이름을 바꾸는 것. `TokenResponse`도 이름은 그대로다
  - DTO의 필드와 메서드를 바꾸는 것. `DoseWithRecord`와 `PrescriptionWithMedicine`의 `::getId` 4개를 람다로 바꾸는 것은 예외다(담당자 결정). 메서드 참조는 `shared`의 `BaseEntity`를 가리켜 AC-5를 어긴다. `SocialIdentity`와 `AppleIdentity`에 빌더와 정적 팩토리 메서드를, 그대로 응답하는 결과 DTO에 `@Schema`를 더하는 것도 예외다
  - 가입의 응답(`SignUpResponse`)에서 회원 정보를 빼는 것
  - 설정 값(`JwtProperties`)을 옮기는 것
  - 입력 DTO가 `command`와 `query` 중 맞는 곳에 있는지를 구조 검사로 확인하는 것. 리뷰가 본다
- 먼저 필요: 없음

## 옮기는 DTO
| 도메인 | `request` | `response` | `command` | `query` | `result` |
|---|---|---|---|---|---|
| `auth` | `AuthLoginRequest`, `AuthLogoutRequest`, `AuthReissueRequest` | | `LoginCredential`, `LogoutRefreshToken`, `ReissueRefreshToken` | | `AppleIdentity`, `SocialIdentity`, `TokenResponse` |
| `family` | `FamilyCreateRequest`, `FamilyJoinRequest`, `FamilyRenameRequest`, `InviteCodeCheckRequest` | `BannedMemberResponse`, `FamilyMemberResponse`, `FamilyResponse`, `InviteCodeResponse`, `InvitedFamilyResponse`, `RemovalNoticeResponse` | `CheckInviteCode`, `JoinFamily`, `NewFamily`, `RenameFamily` | | `FamilyWithMembers`, `InvitedFamily` |
| `medication` | `DoseRecordCreateRequest`, `DoseSkipRequest`, `MedicineRegisterRequest`, `MedicineUpdateRequest`, `PrescriptionCreateRequest`, `PrescriptionEndRequest`, `PrescriptionUpdateRequest` | `DoseResponse`, `MedicineResponse`, `PrescriptionResponse` | `NewDoseRecord`, `NewMedicine`, `NewPrescription`, `UpdateMedicine`, `UpdatePrescription` | `FindDose`, `FindDoseMark` | `DailyDoseMark`, `DoseRecordSummary`, `DoseWithRecord`, `PrescriptionWithMedicine` |
| `member` | `MemberSignUpRequest`, `MemberUpdateRequest`, `MemberWithdrawRequest` | `MemberResponse`, `SignUpResponse` | `ChooseNextLeaders`, `NewMemberProfile`, `NewSignUpConsent`, `NewSocialAccount`, `RevokeAppleToken`, `UpdateMemberProfile` | | `SignUpResult` |
| `pet` | `PetRegisterRequest`, `PetSendToStarRequest`, `PetUpdateRequest` | `PetResponse` | `NewPet`, `UpdatePet` | | |

`CheckInviteCode`는 초대 코드를 확인하면서 틀린 입력을 세어 저장하므로 `command`다.

## 수용 기준
AC-2~AC-5와 AC-8은 오류 응답이 아니라 구조 검사의 실패가 결과다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | `./gradlew build`를 실행한다 | 통과한다. 요청, 응답, 저장한 값을 확인하는 테스트의 기대값은 그대로다 |
| AC-2 | 응용 계층이나 구현 계층의 클래스가 `request`나 `response`의 클래스를 참조한다 | 구조 검사가 실패한다 |
| AC-3 | `command`, `query`, `result`의 클래스가 `request`나 `response`의 클래스를 참조한다 | 구조 검사가 실패한다 |
| AC-4 | 도메인 계층이나 인프라 계층의 클래스가 `dto`의 클래스를 참조한다. 외부 연동 계층의 클래스가 `request`, `response`, `command`, `query`의 클래스를 참조한다 | 구조 검사가 실패한다 |
| AC-5 | `dto`의 클래스가 표현 계층, 응용 계층, 구현 계층, 인프라 계층, 외부 연동 계층, `shared`의 클래스를 참조한다 | 구조 검사가 실패한다 |
| AC-6 | [문서] `src/main`의 패키지를 읽는다 | "옮기는 DTO" 64개가 표의 자리에 있다. 없애기로 한 응답 DTO 4개가 없다. `input`, `presentation/dto`, `application/dto`, `implement/dto` 패키지가 없다 |
| AC-7 | [문서] `docs/architecture.md`, `.claude/rules/conventions.md`, `.claude/rules/testing.md`를 읽는다 | ADR-0024의 결정이 있고, `input` 패키지를 가리키는 문장이 없다 |
| AC-8 | 외부 연동 계층의 클래스가 구현 계층의 인터페이스가 아닌 클래스(record 포함)를 참조한다 | 구조 검사가 실패한다 |
| AC-9 | 로그인, 재발급, 복용 달력, 먹임, 건너뛰기, 복용 목록을 요청한다 | 응답의 JSON이 전과 같다 |
