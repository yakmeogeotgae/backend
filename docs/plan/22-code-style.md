# Plan: 코드 스타일 규칙과 도메인 문서 양식

- 상태: 승인
- spec: `docs/spec/22-code-style.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `TransactionTemplate`을 참조하는 응용 계층 클래스를 잡는 규칙 | AC-1, AC-6 |
| 2 | 이름이 `Command`, `UseCase`로 끝나는 응용 계층 클래스를 잡는 규칙 | AC-2, AC-6 |
| 3 | 응용 계층 `dto`의 클래스가 record인지 검사하는 규칙 | AC-3, AC-6 |
| 4 | 요청 DTO가 도메인 계층을 참조하는지 검사하는 규칙 | AC-4, AC-6 |
| 5 | DTO record의 private `builder()`를 검사하는 규칙 | AC-5, AC-6 |
| 6 | 다섯 규칙을 실제 코드의 구조 검사(`ArchitectureTest`)에 연결 | 전체 검사 통과 |

## 구조
- 규칙은 `ArchitectureRules`에 정적 메서드로 더한다. 루트 패키지를 인자로 받아, 실제 코드와 위반 예시에 같은 규칙을 건다.
- 위반 예시와 통과 예시는 `src/test/java/archfixture/`에 둔다. 통과 예시는 기존 `allowed`에 더한다.
- `ArchitectureRulesTest`가 위반 예시마다 실패를, `allowed`에서 통과를 확인한다. `ArchitectureTest`가 실제 코드에 건다.
