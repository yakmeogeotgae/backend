# Spec: 입력 DTO를 계층 밖 패키지로 이동

- 상태: 승인
- 관련: ADR-0017, ADR-0002, `docs/architecture.md`의 "입력 DTO", `.claude/rules/conventions.md`의 "입력 DTO" (기획 없음)

## 목표
입력 DTO를 계층에 속하지 않는 `{도메인}/input`에 두어, 구현 계층이 입력 DTO를 그대로 받는다. API의 요청과 응답은 그대로다.

## 범위
- 할 것:
  - 아래 "옮기는 입력 DTO" 15개를 `{도메인}/application/dto`에서 `{도메인}/input`으로 옮긴다
  - 구조 검사에 `input` 패키지의 참조 규칙을 더한다
  - `NewPet`과 `UpdatePet`에서 `familyId`를 빼고, 표현 계층과 응용 계층이 `familyId`를 따로 넘긴다
  - 입력 DTO의 값을 3개 이상 꺼내 넘기는 호출 셋(반려동물 등록, 반려동물 정보 수정, 가입)이 입력 DTO를 그대로 넘긴다
  - `PetService`의 NOTE 주석을 지운다
  - ADR-0017을 쓰고 `docs/architecture.md`, `.claude/rules/conventions.md`, `.claude/rules/testing.md`에 반영한다
- 안 할 것:
  - 요청 DTO와 응답 DTO(`presentation/dto`)를 옮기는 것
  - 응용 계층이 돌려주는 DTO 3개(`FamilyWithMembers`, `InvitedFamily`, `SignUpResult`)를 옮기는 것
  - 입력 DTO의 클래스 이름을 바꾸는 것
  - `RenameFamily`와 `JoinFamily`의 `familyId`를 빼는 것. 두 입력 DTO의 대상이 가족이다
  - 값을 2개 이하로 꺼내 넘기는 호출을 바꾸는 것. 예: 회원 정보 변경, 가족 이름 변경, 가족 참여, Apple 토큰 해지
  - "값이 3개 이상이면 입력 DTO를 그대로 넘긴다"를 구조 검사로 확인하는 것. 리뷰가 본다
- 먼저 필요: 없음. 진행 중인 #109와 `PetService`, `PetManager`, 두 클래스의 테스트가 겹친다. 늦게 병합하는 쪽이 기본 브랜치를 반영한다

## 옮기는 입력 DTO
| 도메인 | 입력 DTO |
|---|---|
| `auth` | `LoginCredential`, `LogoutRefreshToken`, `ReissueRefreshToken` |
| `family` | `CheckInviteCode`, `JoinFamily`, `NewFamily`, `RenameFamily` |
| `member` | `ChooseNextLeaders`, `NewMemberProfile`, `NewSignUpConsent`, `NewSocialAccount`, `RevokeAppleToken`, `UpdateMemberProfile` |
| `pet` | `NewPet`, `UpdatePet` |

## 수용 기준
AC-2와 AC-3은 오류 응답이 아니라 구조 검사의 실패가 결과다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | `./gradlew build`를 실행한다 | 통과한다 |
| AC-2 | 도메인 계층, 인프라 계층, 외부 연동 계층의 클래스가 `input` 패키지의 클래스를 참조한다. 계층마다 실패한다 | 구조 검사가 실패한다 |
| AC-3 | `input` 패키지의 클래스가 표현 계층, 응용 계층, 구현 계층, 인프라 계층, 외부 연동 계층, `shared`의 클래스를 참조한다. 계층마다 실패한다 | 구조 검사가 실패한다 |
| AC-4 | [문서] `src/main`의 `{도메인}/input`과 `{도메인}/application/dto`를 읽는다 | "옮기는 입력 DTO" 15개가 `input`에 있고, `application/dto`에는 `FamilyWithMembers`, `InvitedFamily`, `SignUpResult`만 있다 |
| AC-5 | [문서] `NewPet`과 `UpdatePet`을 읽는다 | `familyId`가 없다. `UpdatePet`에는 `petId`가 있다 |
| AC-6 | [문서] 반려동물 등록, 반려동물 정보 수정, 가입의 서비스 메서드를 읽는다 | 구현 계층에 입력 DTO를 그대로 넘긴다. `PetService`에 NOTE 주석이 없다 |
| AC-7 | [문서] `docs/architecture.md`, `.claude/rules/conventions.md`, `.claude/rules/testing.md`를 읽는다 | ADR-0017의 결정, 입력 DTO에 담는 식별자의 기준, 값이 3개 이상인 호출의 요구가 있고, 다른 문장과 어긋나지 않는다 |
| AC-8 | 반려동물 등록, 반려동물 정보 수정, 가입을 바꾸기 전과 같은 요청으로 부른다 | 응답과 저장한 값이 바꾸기 전과 같다 |
