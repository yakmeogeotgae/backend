# Plan: 값 규칙 검증을 도메인 한 곳으로 통일

- 상태: 승인
- spec: `docs/spec/134-domain-value-validation.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 요청 DTO 6개에서 `@NameFormat`을 지우고 `NameFormat`, `NameFormatValidator`를 지운다. spec의 "할 것"에 적은 테스트를 지운다 | AC-1, AC-3 |
| 2 | 남은 테스트로 응답이 그대로인지 확인한다. 새 테스트는 쓰지 않는다 | AC-2: `PetNameTest`, `FamilyNameTest`, `NicknameTest`가 거절과 그 필드를 확인하고, `ApiResponseTest`가 `CustomException.validation`을 400 `DEFAULT_VALIDATION_FAILED`와 필드로 바꾸는 것을 확인한다 |
| 3 | `MemberSignUpRequest`의 동의 세 필드에서 `@AssertTrue`를 지운다. 새 테스트는 쓰지 않는다 | AC-1, AC-3, AC-5: `SignUpConsentTest`가 항목마다 거절과 그 필드를 확인한다 |
| 4 | `.claude/rules/conventions.md`의 "검증", `.claude/rules/testing.md`의 "테스트의 역할"을 바꾼다 | AC-4 |
