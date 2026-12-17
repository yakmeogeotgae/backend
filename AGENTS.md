# 작업 안내

이 저장소는 spec을 먼저 정하고 개발한다.

## 작업을 시작하기 전
AI는 작업을 시작하기 전에 아래 파일을 **반드시** 읽어야 한다.
- `docs/project.md`: 프로젝트 설정
- `docs/guide/collaboration.md`: 협업 방식, AI의 권한, 하면 안 되는 것

Claude Code에서는 `CLAUDE.md`가 두 파일을 `@`로 불러와, AI는 두 파일을 이미 읽은 것이다.

## 필요할 때 읽는 파일
| 파일 | 내용 |
|---|---|
| `docs/guide/documents.md` | 문서 정책과 양식 |
| `docs/architecture.md` | 구조, 의존 방향, 계층의 책임, 트랜잭션 |
| `.claude/rules/conventions.md` | 코드 작성 방법 |
| `.claude/rules/api-design.md` | 클라이언트가 보는 API의 약속 |
| `.claude/rules/testing.md` | 테스트 규칙 |
| `.claude/rules/doc-style.md` | 문서의 문체와 문장을 더하는 기준 |
| `docs/domain/`, `docs/adr/` | 도메인과 결정 |

Claude Code는 `paths`에 맞는 파일을 읽거나 쓰면 `.claude/rules/`의 그 규칙을 자동으로 읽는다.
