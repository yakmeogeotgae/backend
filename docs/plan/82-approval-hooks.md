# Plan: 승인과 흐름을 권한 설정과 훅으로 강제

- 상태: 승인
- spec: `docs/spec/82-approval-hooks.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `src/` 수정의 판정 | AC-1, AC-2, AC-3, AC-4, AC-5: 임시 저장소와 워크트리를 만들고 훅에 입력을 주는 테스트 |
| 2 | PR 생성의 판정 | AC-6, AC-7: 같은 방법의 테스트 |
| 3 | 리뷰어 응답의 판정, 리뷰어의 "에러 핸들링" | AC-8, AC-9: 두 전달 방식의 입력을 주는 테스트. AC-14 |
| 4 | 권한 설정과 훅 연결 | AC-10, AC-11, AC-12. 설정과 훅을 임시 저장소에 복사해 `claude -p`(auto 모드)로 묻기, 차단, 거절 셋을 실제로 확인 |
| 5 | CI, `docs/project.md`의 명령, `.gitignore`의 `__pycache__/` | AC-13, AC-14: 두 테스트 명령을 로컬에서 실행 |

## 구조
- 훅은 `.claude/hooks/guard.py` 하나다. Python 표준 라이브러리만 쓴다. 표준 입력의 JSON을 읽어 파일 수정, PR 생성, 리뷰어 응답의 판정 중 하나를 한다.
- 파일 수정의 판정은 고치는 파일의 폴더에서 `git`으로 워크트리, 브랜치, 저장소 안의 경로를 읽는다. 기본 브랜치의 이름은 `docs/project.md`에서 읽는다.
- 리뷰어의 응답은 `auto` 모드에서는 `SubagentHandback` 호출(`PreToolUse`)로, 그 밖에는 `SubagentStop`의 마지막 응답으로 받는다.
- 설정의 훅 명령은 `$CLAUDE_PROJECT_DIR/.claude/hooks/guard.py`가 있을 때만 실행한다.
- 테스트는 `.claude/hooks/test_guard.py`이고 `python3 -m unittest discover -s .claude/hooks`로 실행한다.
