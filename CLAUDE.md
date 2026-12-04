@AGENTS.md
@docs/project.md
@docs/guide/collaboration.md

## 개발 흐름
흐름과 승인은 `docs/guide/flow.md`에 있다.

- AI는 티켓 작업을 `/next`로 **반드시** 시작해야 한다.
- 지금 폴더가 이미 시작한 티켓의 워크트리이면, AI는 `/next` 없이 `work` 스킬로 **이어서 할 수 있다**. `/clear` 뒤의 새 대화가 그런 경우다.
- AI는 티켓을 진행할 때 `work` 스킬을 **반드시** 따라야 한다.
- AI는 코드를 쓰기 전에 `docs/architecture.md`를 **반드시** 읽어야 한다.

## 읽기
대화에 한 번 들어온 내용은 그 뒤의 모든 요청에 실린다. 측정한 값은 `docs/troubleshooting/context-usage.md`에 있다.

- AI는 파일을 Read 도구로 **반드시** 읽어야 한다. Bash로 읽은 규칙 파일(`.claude/rules/`)은 자동으로 들어오는 규칙과 겹쳐 두 번 실린다.
- 파일 여럿을 읽으면, AI는 한 턴에 Read 여러 개로 **반드시** 읽어야 한다.
- AI는 이미 대화에 들어와 있는 규칙 파일과 `@`로 불러온 파일을 **절대** 다시 읽어서는 안 된다.
- AI는 명령의 출력에서 필요한 부분만 **반드시** 받아야 한다. diff는 `git diff --stat`을 먼저 보고, Gradle의 출력은 실패한 부분만 본다.
