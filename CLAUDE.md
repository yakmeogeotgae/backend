@AGENTS.md
@docs/project.md
@docs/guide/collaboration.md

## 개발 흐름
흐름과 승인은 `docs/guide/flow.md`에 있다.

- 티켓 작업은 `/next`로 시작한다. 지금 폴더가 이미 시작한 티켓의 워크트리인 경우에는 `/next` 없이 `work` 스킬로 이어서 해도 된다. `/clear` 뒤의 새 대화가 그런 경우다.
- 티켓은 `work` 스킬을 따라 진행한다.
- 코드를 쓰기 전에 `docs/architecture.md`를 읽는다.

## 읽기
대화에 한 번 들어온 내용은 그 뒤의 모든 요청에 실린다. 측정한 값은 `docs/troubleshooting/context-usage.md`에 있다.

- 파일은 Read 도구로 읽는다. Bash로 읽은 규칙 파일(`.claude/rules/`)은 자동으로 들어오는 규칙과 겹쳐 두 번 실린다.
- 파일 여럿을 읽을 때는 한 턴에 Read 여러 개로 읽는다.
- 이미 대화에 들어와 있는 규칙 파일과 `@`로 불러온 파일은 다시 읽지 않는다.
- 명령의 출력은 필요한 부분만 받는다. diff는 `git diff --stat`을 먼저 보고, Gradle의 출력은 실패한 부분만 본다.
