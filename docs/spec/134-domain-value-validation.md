# Spec: 값 규칙 검증을 도메인 한 곳으로 통일

- 상태: 승인
- 관련: `.claude/rules/conventions.md`의 "검증", `.claude/rules/testing.md`의 "테스트의 역할" (기획 없음)

## 목표
이름 규칙(길이, 문자, 공백 정리)을 도메인 값 객체(`PetName`, `FamilyName`, `Nickname`)에만 둔다. 요청 DTO는 필수 여부와 타입을 검사하고, 값의 규칙을 다시 검사하지 않는다. 가입 동의의 규칙(`true`여야 한다)도 도메인 `SignUpConsent`에만 둔다. 규칙이 바뀌면 고칠 곳이 한 곳이 된다.

## 범위
- 할 것:
  - `@NameFormat`, `NameFormatValidator`와 요청 DTO 6개(`PetRegisterRequest`, `PetUpdateRequest`, `FamilyCreateRequest`, `FamilyRenameRequest`, `MemberSignUpRequest`, `MemberUpdateRequest`)의 사용을 지운다. 규칙의 설명은 `@Schema`에 그대로 둔다
  - 요청 DTO가 이름 규칙으로 거절하는 것을 확인하던 테스트를 지운다
    - `PetControllerTest`: 이름 31자의 등록과 정보 수정 거절 2개
    - `FamilyControllerTest`: 받지 않는 문자가 있는 가족 만들기 거절 1개
    - `MemberControllerTest`: 규칙에 맞지 않는 닉네임의 가입 거절 1개, 회원 정보 변경 거절의 매개변수 중 닉네임이 어긋난 경우(`"누나!"`) 1개. 프로필 아이콘이 어긋난 경우는 남긴다
    - `PetNameRequestTest`, `FamilyNameRequestTest`, `NicknameRequestTest`
  - `MemberSignUpRequest`의 동의 세 필드(`termsAgreed`, `privacyAgreed`, `ageConfirmed`)에서 `@AssertTrue`를 지운다. 필수 여부의 `@NotNull`은 남긴다. 지울 테스트는 없다. 동의의 거절은 `SignUpConsentTest`만 확인한다
  - `.claude/rules/conventions.md`의 "검증"과 `.claude/rules/testing.md`의 "테스트의 역할"을 바꾼다 (아래 "규칙 문서의 변경")
- 안 할 것:
  - 응답 메시지와 오류 코드를 바꾸는 것. 도메인 값 객체의 사유는 지금 요청 DTO의 사유와 같다
  - 요청에 이름 규칙 위반과 다른 거절이 함께 있을 때의 응답을 지금과 같게 맞추는 것. 이름은 서비스 안에서 검사하므로 아래처럼 달라진다
    - 요청 DTO의 다른 필드도 어긋남(예: `icon`이 없음): 지금은 `name`과 `icon` 둘을 알린다. 바꾼 뒤에는 `icon`만 알린다
    - 다른 가족의 반려동물을 바꾸는 요청의 이름이 어긋남: 지금은 400이다. 바꾼 뒤에는 404다
    - 가족장이 아닌 구성원이 가족 이름을 바꾸는 요청의 이름이 어긋남: 지금은 400이다. 바꾼 뒤에는 403이다
  - 가입에서 동의 둘 이상이 `true`가 아닐 때의 응답을 지금과 같게 맞추는 것. 지금은 어긋난 항목을 모두 알린다. 바꾼 뒤에는 `SignUpConsent`가 검사하는 순서의 첫 항목만 알린다(예: `termsAgreed`와 `privacyAgreed`가 `false`이면 `termsAgreed`만)
  - 가입의 순서를 바꾸는 것. 가입은 지금도 카카오를 부르기 전에 닉네임을 검사한다(15:AC-10)
- 먼저 필요: 없음. #121(약 등록)이 이 규칙으로 개발하므로 이 티켓을 먼저 병합한다

## 규칙 문서의 변경
`.claude/rules/conventions.md`의 "검증"

| 전 | 후 |
|---|---|
| 요청 DTO는 위의 값을 도메인과 같은 기준으로 **반드시** 검사해야 한다. | 요청 DTO는 위의 값의 규칙(예: 길이, 문자, 공백 정리)을 **절대** 검사해서는 안 된다. 필수 여부는 이 요구의 대상이 아니다. |

`.claude/rules/testing.md`의 "테스트의 역할"

| 곳 | 전 | 후 |
|---|---|---|
| 표의 표현 계층 테스트 | ... 요청의 검증이 걸려 있는 것, 요청 DTO의 검증이 도메인과 같은 것 | ... 요청의 검증이 걸려 있는 것 |
| 다시 확인의 예외 | 표현 계층의 "요청의 검증이 걸려 있는 것"과 "요청 DTO의 검증이 도메인과 같은 것", 응용 계층의 ... | 표현 계층의 "요청의 검증이 걸려 있는 것", 응용 계층의 ... |

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | `./gradlew build`를 실행한다 | 통과한다 |
| AC-2 | 반려동물 등록, 반려동물 정보 수정, 가족 만들기, 가족 이름 변경, 가입, 회원 정보 변경에 이름 규칙을 어긴 이름을 보낸다. 다른 값은 맞다 | 지금과 같이 400 `DEFAULT_VALIDATION_FAILED`로 거절한다. `error.data`에 `field`가 `name`(가입과 회원 정보 변경은 `nickname`)인 항목이 있다 |
| AC-3 | [문서] `src/main`을 `NameFormat`과 `AssertTrue`로 검색한다 | 둘 다 결과가 없다 |
| AC-4 | [문서] `.claude/rules/conventions.md`와 `.claude/rules/testing.md`를 읽는다 | "규칙 문서의 변경"의 후 문장이 있고, 다른 문장과 어긋나지 않는다 |
| AC-5 | 가입에 동의 세 항목 중 하나만 `false`로 보낸다. 다른 값은 맞다 | 지금과 같이 400 `DEFAULT_VALIDATION_FAILED`로 거절한다. `error.data`에 `field`가 `false`인 항목의 이름인 항목이 있다 |

## 정해야 할 것
없음
