# Plan: 자잘한 정리 모음 처리

- 상태: 승인
- spec: `docs/spec/51-small-cleanup.md`

화면 검사의 테스트는 `python3 -m unittest discover -s .claude/skills/report/scripts`로 실행한다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `test_check_review.py`에 `[문서]` 기준의 테스트를 먼저 쓰고(red) `check_review.py`를 고친다 | AC-4, AC-5, AC-6, AC-7 (unittest) |
| 2 | `documents.md`의 "spec", `code-review-data.md`, `code-reviewer.md`에 `[문서]`를 적는다 | AC-8, AC-9 (읽어서) |
| 3 | `next` 스킬과 `work` 스킬을 고친다 | AC-1, AC-2 (읽어서) |
| 4 | 컨벤션의 "서비스와 구현 계층"과 "엔티티"를 고친다 | AC-3, AC-10 (읽어서) |
| 5 | `Family`, `RefreshToken`, `SocialAccount`의 `null`만 막는 `validate`를 없앤다 | AC-11 (기존 테스트) |
| 6 | 소셜 계정의 조회를 상태 조건이 있는 쿼리 메서드로 바꾼다 | AC-12 (`SocialAccountReaderTest`의 기존 테스트) |

## 구조
- 새 클래스는 없다.
- 화면 검사: 파일 위치를 받는 조건이 "문서 티켓"에서 "문서 티켓이거나 지금 spec의 그 기준이 `[문서]` 기준"으로 넓어진다.
- 엔티티: 정적 팩토리 메서드는 필드를 채우는 줄에서 `requireNonNull`을 부른다. `RefreshToken.reissue`는 상태를 바꾸기 전에 새 해시의 `null`을 막는다.
- `SocialAccountRepository`: `findByProviderAndProviderMemberId`를 `findByProviderAndProviderMemberIdAndStatus`로 바꾸고, `SocialAccountReader`가 `ACTIVE`를 넘긴다. 가입 여부를 보는 `existsByProviderAndProviderMemberId`는 그대로다.
