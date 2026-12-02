# Plan: 샘플과 개인 컨벤션의 코드 스타일 반영

- 상태: 승인
- spec: `docs/spec/24-code-style-sync.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `@Entity`의 생성자를 검사하는 규칙 (매개변수 있는 생성자 금지, 기본 생성자는 `protected`) | AC-1, AC-2, AC-10 |
| 2 | `@Embeddable` 클래스가 record인지 검사하는 규칙 | AC-3, AC-10 |
| 3 | `Controller`가 Swagger 어노테이션을 쓰지 않는지 검사하는 규칙 | AC-4, AC-10 |
| 4 | `Controller`와 `ControllerDocs`의 짝, 요청 매핑 메서드와 Docs 메서드의 짝을 검사하는 규칙 | AC-5, AC-6, AC-10 |
| 5 | `ControllerDocs`의 `@Tag`와 추상 메서드의 `@Operation`을 검사하는 규칙 | AC-7, AC-10 |
| 6 | `presentation` `dto`의 record 컴포넌트에 `@Schema`가 있는지 검사하는 규칙 | AC-8, AC-10 |
| 7 | `Reader`의 공개 메서드가 `find`, `exists`, `count`로 시작하는지 검사하는 규칙 | AC-9, AC-10 |
| 8 | 일곱 규칙을 실제 코드의 구조 검사(`ArchitectureTest`)에 연결 | 전체 검사 통과 |
| 9 | `docs/conventions.md`와 `docs/architecture.md`에 spec의 "문서에 옮기는 규칙"을 `반드시`/`절대` 문장으로 옮김 | spec의 규칙 표 |
| 10 | `code-reviewer`의 점검 항목에 표의 "리뷰" 규칙을 더함 | spec의 규칙 표 |

## 구조
- 규칙은 `ArchitectureRules`에 정적 메서드로 더한다. 루트 패키지를 인자로 받아, 실제 코드와 위반 예시에 같은 규칙을 건다(#22와 같다).
- 위반 예시와 통과 예시는 `src/test/java/archfixture/`에 둔다. 통과 예시는 기존 `allowed`에 더한다. 위반 예시는 조건마다 하나씩 둔다.
- Swagger 어노테이션은 클래스 파일에 남는 어노테이션이라 ArchUnit이 읽는다. 검사 대상 코드를 위해 `ArchitectureRulesTest`의 fixture에서 Swagger 의존을 쓴다.
- 문서의 문장은 기존 절에 맞춰 넣는다. 엔티티와 값 객체는 `conventions.md`의 "값 객체" 근처에, 계층의 책임과 트랜잭션은 `architecture.md`에 둔다. 새 절은 "엔티티", "검증", "API 문서", "이름", "로그"다.
- 서비스, 구현 계층, 입력 DTO의 새 클래스는 만들지 않는다.
