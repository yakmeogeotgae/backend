# Plan: `@Covers`에 spec 번호 붙이기

- 상태: 승인
- spec: `docs/spec/27-covers-spec-number.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `Covers`를 `RUNTIME`으로 바꾸고, 값의 모양과 spec 파일, spec의 AC, 도메인 규칙 ID를 확인하는 구조 검사 규칙 | AC-1(조건마다), AC-2, AC-3, AC-4, AC-5(클래스와 메서드), AC-6(두 종류가 함께 있는 값, 다른 spec이 함께 있는 값), AC-7 |
| 2 | 기존 테스트의 `@Covers` 값을 새 형식으로 고침 | AC-8: 실제 테스트 코드에 규칙을 걸어 통과한다. 고친 뒤에도 `./gradlew build`가 통과한다 |
| 3 | `docs/testing.md`에 `@Covers` 형식, `code-reviewer`에 점검 항목 | 문서 변경이라 테스트가 없다. 리뷰어가 문장을 읽고 확인한다 |

## 구조
- 규칙은 `ArchitectureRules`에 정적 메서드로 더한다. 검사할 클래스의 패키지와 함께 spec 폴더와 도메인 폴더의 경로를 인자로 받아, 실제 테스트 코드와 예시에 같은 규칙을 건다.
- spec의 AC 번호와 도메인의 규칙 ID를 읽는 일은 테스트 쪽의 도우미 클래스 하나(`SpecIds`)가 맡는다. `docs/spec/번호-*.md`의 수용 기준 표에서 `AC-n`을, `docs/domain/*.md`에서 `R-…`를 읽는다. 호출 순서나 트랜잭션은 없다.
- 위반 예시와 통과 예시는 `src/test/java/archfixture/`에 두고, 예시 spec과 예시 도메인 문서는 `src/test/resources/`에 둔다. 예시 문서는 실제 `docs/`와 섞이지 않는다.
- 새 테스트 클래스 하나가 위반 예시마다 실패를, 통과 예시에서 통과를 확인한다. 실제 테스트 코드에 규칙을 거는 테스트는 테스트 클래스만 가져오는 설정(`ImportOption.OnlyIncludeTests`)을 쓴다.
- 기존 값을 고칠 때, 파일마다 처음 만든 커밋(`git log --diff-filter=A`)의 티켓을 spec으로 하고 AC가 그 spec에 있는지 규칙으로 대어 본다.
