# Spec: 규칙 문서의 내용 재배치와 중복 정리

- 상태: 승인
- 관련: `docs/architecture.md`, `docs/conventions.md`, `docs/testing.md`, `docs/guide/flow.md`, `docs/guide/collaboration.md`, `docs/guide/documents.md`, `.claude/agents/code-reviewer.md` (기획 없음)

## 목표
요구를 맞는 문서 한 곳에 둔다. 요구의 키워드와 조건은 바꾸지 않는다. 서버의 API와 동작은 그대로다.

## 범위
- 할 것:
  - "옮기는 요구"의 표대로 요구를 옮긴다
  - API 요구를 담는 새 문서 `docs/api-design.md`를 만든다
  - "지우는 중복"의 표대로 두 곳에 있는 요구를 한 곳에만 둔다
  - `docs/conventions.md`에서 이름이 같은 절을 구분한다
  - 참고 저장소의 로컬 사본 경로를 지운다
  - 코드를 쓰기 전에 읽는 문서에 `docs/architecture.md`와 `docs/api-design.md`를 더한다
  - 리뷰어의 "구조 검사가 잡지 못하는 영역" 목록을 한 곳에 둔다
  - 옮긴 요구를 가리키는 문서, 스킬, 리뷰어의 참조를 고친다
  - 규칙 문서, 스킬, 리뷰어에서 낡은 문장, 서로 모순되는 요구, 두 곳에 있는 요구를 찾아 고친다
  - Spring의 기능을 확인하는 테스트의 요구를 금지 하나로 맞춘다
  - 문서의 상태를 적는 요구를 지금 상태를 적는 문서에 맞춘다
- 안 할 것:
  - 요구의 키워드나 조건을 바꾸는 것. 위의 두 줄은 담당자가 정한 예외다.
  - `docs/guide/collaboration.md`에서 사람의 규칙과 AI의 금지로 두 번 적은 요구를 줄이는 것. AI의 금지는 한곳에 모아 둔다.
  - 규칙 문서를 `.claude/rules/`로 옮기는 것
  - `.claude/skills/work/references/develop.md`가 다시 적은 테스트 규칙을 줄이는 것. `docs/testing.md`를 읽지 않은 때의 안전망이다.
  - 구조 검사를 더하는 것
  - 병합한 spec, plan, 일지가 가리키는 옛 위치를 고치는 것
- 먼저 필요: 없음

## 옮기는 요구
| # | 요구 | 지금 있는 곳 | 옮길 곳 |
|---|---|---|---|
| 1 | spec과 domain에 정한 동작 규칙을 테스트로 확인한다 | `docs/guide/flow.md`의 "검사로 올리기" | `docs/testing.md`의 "검증 범위" |
| 2 | 불변식마다 확인하는 테스트를 작성한다 | `docs/guide/documents.md`의 "도메인" | `docs/testing.md`의 "검증 범위" |
| 3 | 수용 기준의 묶은 조건도 조건마다 테스트한다 | `docs/guide/documents.md`의 "spec" | `docs/testing.md`의 "검증 범위" |
| 4 | 외부 시스템의 응답을 기다리는 동안 DB 트랜잭션을 열어 두지 않는다 | `docs/conventions.md`의 "서버" | `docs/architecture.md`의 "트랜잭션" |
| 5 | 응용 계층은 `TransactionTemplate`을 쓰지 않는다. 함께 저장하는 구현 계층의 메서드는 `@Transactional`을 선언한다. 외부 시스템을 부르는 응용 계층의 메서드는 `@Transactional`을 선언하지 않는다 | `docs/conventions.md`의 "서비스와 구현 계층" | `docs/architecture.md`의 "트랜잭션" |
| 6 | 서비스는 업무의 핵심 흐름만 가진다 | `docs/conventions.md`의 "서비스와 구현 계층" | `docs/architecture.md`의 "계층의 책임" |
| 7 | 순환 의존을 만들지 않는다 | `docs/conventions.md`의 "의존" | `docs/architecture.md`의 "의존 방향" |
| 8 | 도메인 사이에 값 객체를 공유하지 않는다. 다른 도메인의 값은 값으로만 받아 자기 도메인의 것으로 가진다 | `docs/conventions.md`의 "값 객체" | `docs/architecture.md`의 "도메인" |
| 9 | "API" 절의 요구 전부와 기준 코드를 가리키는 문장 | `docs/conventions.md`의 "API" | `docs/api-design.md` |
| 10 | 요청의 enum 필드에 상수가 아닌 값이 오면 400으로 거절한다 | `docs/conventions.md`의 "값 객체" | `docs/api-design.md` |
| 11 | 액세스 토큰과 리프레시 토큰을 `TokenResponse` 하나로 묶어 돌려준다 | `docs/conventions.md`의 "응답 DTO" | `docs/api-design.md` |
| 12 | 첫 기능 티켓의 코드가 기준 코드다. 참고 저장소는 커밋까지 적는다. 참고 저장소에서 코드의 구조와 모양만 가져온다 | `docs/guide/flow.md`의 "첫 티켓" | `docs/conventions.md`의 "이 프로젝트" |
| 13 | 티켓마다 워크트리 하나와 대화 하나를 쓴다. 승인 ①②와 AI 리뷰를 티켓마다 따로 받는다. 같은 테이블의 더 늦은 마이그레이션이 있으면 일시를 바꾼다 | `docs/guide/flow.md`의 "병렬 작업" | `docs/guide/collaboration.md`의 "병렬 작업" |

## 지우는 중복
| 요구 | 지우는 곳 | 남는 곳 |
|---|---|---|
| 기존 spec대로 버그를 고치면 버그를 재현하는 테스트를 추가한다 | `docs/guide/flow.md`의 "승인 ①을 건너뛰는 티켓" | `docs/testing.md`의 "버그" |
| AI는 승인 없이 위키를 고치지 않는다 | `docs/guide/documents.md`의 "기획" | `docs/guide/collaboration.md`의 "AI가 하면 안 되는 것" |
| `docs/architecture.md`의 의존 방향을 지킨다 | `docs/conventions.md`의 "의존" | `docs/architecture.md`의 "의존 방향"의 요구들 |

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | `docs/testing.md`의 "검증 범위"를 읽는다 | "옮기는 요구"의 1~3번이 옮기기 전의 키워드와 조건으로 있다 |
| AC-2 | `docs/architecture.md`의 "트랜잭션"을 읽는다 | 4~5번이 옮기기 전의 키워드와 조건으로 있고, 다른 문서를 가리키는 문장이 없다 |
| AC-3 | `docs/architecture.md`의 "계층의 책임", "의존 방향", "도메인"을 읽는다 | 6~8번이 옮기기 전의 키워드와 조건으로 있다 |
| AC-4 | `docs/api-design.md`를 읽는다 | 9~11번이 옮기기 전의 키워드와 조건으로 있다 |
| AC-5 | `docs/conventions.md`의 "이 프로젝트"를 읽는다 | 12번이 옮기기 전의 키워드와 조건으로 있다. 참고 저장소는 URL과 커밋으로만 적혀 있다 |
| AC-6 | `docs/guide/collaboration.md`의 "병렬 작업"을 읽는다 | 13번이 옮기기 전의 키워드와 조건으로 있다 |
| AC-7 | 요구가 원래 있던 `docs/guide/flow.md`, `docs/guide/documents.md`, `docs/conventions.md`를 읽는다 | 1~13번과 "지우는 중복"의 요구가 없다. `docs/guide/flow.md`에 "병렬 작업" 절이 없다 |
| AC-8 | `docs/conventions.md`의 절 제목을 읽는다 | 이름이 같은 절이 없다 |
| AC-9 | `.claude/agents/code-reviewer.md`를 읽는다 | "구조 검사가 잡지 못하는 영역" 목록이 점검 항목 5번 한 곳에만 있다. 두 목록에 있던 항목이 모두 그 목록에 있다 |
| AC-10 | `CLAUDE.md`와 `.claude/skills/work/references/develop.md`를 읽는다 | 코드를 쓰기 전에 읽는 문서가 `docs/architecture.md`, `docs/conventions.md`, `docs/api-design.md`다 |
| AC-11 | `AGENTS.md`, `docs/guide/documents.md`의 "문서 종류", `.claude/skills/work/references/documents.md`, `.claude/agents/code-reviewer.md`, `docs/adr/0005-api-conventions.md`를 읽는다 | API 요구의 위치로 `docs/api-design.md`를 가리킨다 |
| AC-12 | `AGENTS.md`, `CLAUDE.md`, `docs/`의 규칙 문서(`docs/architecture.md`, `docs/conventions.md`, `docs/api-design.md`, `docs/testing.md`, `docs/guide/`), `.claude/`의 스킬과 리뷰어를 읽는다 | 낡은 문장, 서로 모순되는 요구, 두 곳에 있는 요구가 없다 |
| AC-13 | `docs/testing.md`의 "입력 검증"과 "Spring의 기능"을 읽는다 | Spring의 기능을 확인하는 테스트는 금지 하나로만 적혀 있다. "입력 검증"의 권장은 Spring을 예로 들지 않는다 |
| AC-14 | `docs/guide/documents.md`의 "정책"을 읽는다 | 상태를 적는 문서가 아키텍처, domain, ADR, spec, plan이다 |

## API
없음

## 데이터 변경
없음

## 정해야 할 것
없음
