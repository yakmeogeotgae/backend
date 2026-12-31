# Plan: 컨벤션과 테스트 규칙의 검사 다섯 개 추가

- 상태: 승인
- spec: `docs/spec/83-convention-checks.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 테스트 코드의 비활성화 표시, `sleep`, `@Transactional`을 막는 규칙 | AC-1, AC-2, AC-3 |
| 2 | 도메인 객체의 현재 시각 직접 읽기를 막는 규칙 | AC-4 |
| 3 | 구현 계층 메서드 이름의 인프라 용어를 막는 규칙 | AC-6, AC-7 |
| 4 | 소스를 읽는 `var` 검사. 소스만 바뀌어도 테스트가 다시 돌게 Gradle의 입력에 `src`를 더한다 | AC-5, AC-10 |
| 5 | 소스를 읽는 줄바꿈 검사, 걸리는 줄의 수정, 컨벤션의 문장 | AC-8, AC-9, AC-12 |
| 6 | 다섯 검사를 지금의 코드에 연결 | AC-11, 전체 검사 통과 |
| 7 | 리뷰어와 테스트 규칙의 설명, 구조 검사의 범위를 적은 다른 곳 | AC-13 |

## 구조
모두 `src/test/java/com/yakmeogeotgae/architecture`에 둔다. 제품 코드의 구조는 바뀌지 않는다.

| 검사 | 규칙 | 지금의 코드에 거는 곳 | 위반 예시 |
|---|---|---|---|
| 도메인의 현재 시각, 구현 계층의 이름 | 기존 `ArchitectureRules` | 기존 `ArchitectureTest` | `archfixture` |
| 테스트의 비활성화, `sleep`, `@Transactional` | `TestCodeRules` (ArchUnit) | `TestCodeTest` (테스트 클래스만 읽는다) | `archfixture`. JUnit이 실행하지 않게 테스트 메서드를 가진 예시는 추상 클래스로 둔다 |
| `var`, 줄바꿈 | `SourceRules` (JDK의 `com.sun.source` 파서. 새 의존성 없음) | `SourceTest` | 테스트 안의 문자열 |

- 규칙의 위반과 통과는 `ArchitectureRulesTest`, `TestCodeRulesTest`, `SourceRulesTest`가 확인한다.
- `var`는 `src/main`에, 줄바꿈은 `src` 전체에 건다.
