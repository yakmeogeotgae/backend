# Plan: 컨텍스트 사용량 줄이기

- 상태: 승인
- spec: `docs/spec/98-reduce-context-usage.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 훅: 승인 ①의 대화에서 `src/` 수정 거절 | AC-1, AC-2, AC-3, AC-4: 임시 저장소와 티켓 브랜치를 만들고 훅에 세션 ID가 다른 입력을 주어 실행으로 확인 |
| 2 | 훅: Bash로 규칙 파일을 통째로 출력하면 거절 | AC-5, AC-6: 훅에 명령을 주어 실행으로 확인 |
| 3 | 훅: 저장된 출력을 범위 없이 Read하면 거절, matcher에 `Read` | AC-7, AC-8: 훅에 입력을 주어 실행으로 확인. AC-16 |
| 4 | `work` 스킬(멈춤, 확인 항목, 단계 판단), `docs/guide/flow.md`, `docs/guide/collaboration.md`, `next` 스킬 | AC-9, AC-10, AC-11, AC-15 |
| 5 | `CLAUDE.md`의 "읽기"와 "개발 흐름", 스킬의 규칙 읽기 지시 | AC-12, AC-13, AC-14 |
| 6 | 트러블슈팅 문서 | AC-17. AC-18: 문서의 측정 방법을 #89 티켓의 세션 기록에 실행 |

## 구조
- 훅은 `.claude/hooks/guard.py` 그대로다. 판정 셋을 더한다.
  - 승인 ①의 대화: 훅이 파일 수정 도구나 Bash의 호출을 받을 때 그 워크트리의 티켓 spec이 `초안`이면 입력의 `session_id`를 그 워크트리의 Git 폴더(`git rev-parse --git-dir`. 예: `.git/worktrees/backend-98/`)에 `claude-draft-session` 파일로 적는다. `src/` 수정에서 spec이 `승인`이고, 그 파일의 값이 입력의 `session_id`와 같고, `src/`의 변경이 없으면 거절한다. Git 폴더는 워크트리마다 따로 있고, 커밋되지 않고, 워크트리를 지우면 함께 지워진다.
  - `src/`의 변경: 갈라진 지점(`git merge-base origin/<기본 브랜치> HEAD`)과 작업 폴더의 차이(`git diff --quiet <갈라진 지점> -- src`)와 새 파일(`git status --porcelain -- src`)로 본다. 갈라진 지점을 읽지 못하면 통과한다.
  - 규칙 파일: 명령을 `shlex`로 낱말과 연산자(`;`, `&`, `|`, `(`, `)`, 줄바꿈)로 나눈다. 연산자 뒤에서 환경 변수 대입(`A=1`)과 셸의 낱말(`do`, `then`, `else`, `{`, `!`, `time`, `command`)을 건너뛴 첫 낱말이 `cat`, `bat`, `nl`, `less`, `more`이고 뒤의 낱말에 `.claude/rules/`가 있으면 거절한다. 따옴표 안의 글자는 낱말 하나라 명령으로 보지 않는다.
  - 저장된 출력: `Read`의 `file_path`에 `tool-results` 폴더가 있고 `offset`, `limit`, `pages`가 모두 없으면 거절한다. `git`을 부르지 않는다.
- 측정 방법은 세션 기록(`~/.claude/projects/<폴더>/<세션 ID>.jsonl`)에서 요청마다 `input_tokens`, `cache_read_input_tokens`, `cache_creation_input_tokens`를 더하는 Python 코드다. 파일로 두지 않고 트러블슈팅 문서(`docs/troubleshooting/context-usage.md`)의 "재현"에 코드 블록으로 적는다.
