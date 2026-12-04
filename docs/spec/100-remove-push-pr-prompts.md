# Spec: push와 PR 생성의 확인 창 제거

- 상태: 승인
- 관련: `docs/guide/collaboration.md`의 "AI의 권한"과 "AI가 하면 안 되는 것", `.claude/skills/next/SKILL.md`의 "완료 처리", `docs/spec/82-approval-hooks.md` (기획 없음)

## 목표
승인 ②를 준 담당자는 push와 PR 생성을 다시 허락하지 않는다. 담당자가 확인하면 AI는 병합한 작업의 원격 브랜치를 지운다.

## 범위
- 할 것:
  - `.claude/settings.json`의 `permissions.ask`를 지우는 것
  - 권한 설정이 push나 PR 생성 전에 묻는다고 적은 현재 문서를 맞추는 것
  - 병합한 작업의 원격 브랜치를 `/next`에서 담당자의 확인 뒤에 지우도록 `docs/guide/collaboration.md`와 `/next`를 고치는 것
- 안 할 것:
  - `permissions.deny`의 수정. 기본 브랜치 push, force push, `--no-verify`, 브랜치 이름을 생략한 push의 차단은 그대로다. `main`과 `develop`의 원격 삭제도 지금의 줄이 거절한다.
  - 병합하지 않은 작업의 원격 브랜치 삭제를 권한 설정으로 막는 것. 이 변경 뒤에는 `docs/guide/collaboration.md`의 "AI가 하면 안 되는 것"의 규칙만 그 삭제를 막는다.
  - 훅의 수정. 훅은 리뷰 파일이 없는 티켓 브랜치의 PR 생성을 지금처럼 거절한다.
  - 따옴표 안의 명령 치환으로 부른 PR 생성(예: `url="$(gh pr create …)"`)을 막는 것. 훅은 그 명령을 판정하지 않아, 이 변경 뒤에는 리뷰 파일이 없어도 PR이 만들어진다.
  - 승인 ② 전의 push를 권한 설정으로 막는 것. 이 변경 뒤에는 `docs/guide/collaboration.md`의 "Git"의 규칙만 그 push를 막는다.
  - PR을 만든 뒤의 push를 권한 설정으로 묻는 것. 권한 설정은 첫 push와 그 뒤의 push를 구분하지 못한다. AI는 지금처럼 대화에서 담당자의 확인을 받는다(`docs/guide/collaboration.md`의 "AI의 권한").
  - `permissions.allow`에 push와 PR 생성을 넣는 것. `auto`가 아닌 권한 모드에서는 Claude Code가 허용 목록에 없는 명령을 지금처럼 묻는다.
  - #82의 spec 수정. 병합한 spec은 고치지 않는다. 이 spec의 AC-3이 #82의 AC-10을 대체한다.
- 먼저 필요: 없음

## 용어
| 용어 | 뜻 |
|---|---|
| 권한 설정 | `.claude/settings.json`의 `permissions` |
| 현재 문서 | `AGENTS.md`, `CLAUDE.md`, `.claude/`, `docs/`. `docs/spec/`, `docs/plan/`, `docs/journal/`, `docs/troubleshooting/`은 뺀다 |

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | `auto` 모드의 Claude가 티켓 브랜치를 이름을 적어 push한다(`git push -u origin <브랜치>`, `git -C <경로> push -u origin <브랜치>`) | 권한 설정이 사람에게 묻지 않는다 |
| AC-2 | `auto` 모드의 Claude가 `gh pr create`를 실행한다 | 권한 설정이 사람에게 묻지 않는다. 훅의 판정은 #82의 AC-6, AC-7과 같다 |
| AC-3 | [문서] `.claude/settings.json`의 `permissions`를 읽는다 | `ask`가 없다 |
| AC-4 | [문서] `.claude/settings.json`의 `permissions.deny`와 `hooks`를 읽는다 | 기본 브랜치의 것과 같다 |
| AC-5 | [문서] 현재 문서와, 이 티켓이 아닌 열린 티켓의 본문을 검색한다 | 권한 설정이 push나 PR 생성 전에 묻는다는 문장이 없다 |
| AC-6 | `./gradlew build`를 실행한다 | 통과한다 |
| AC-7 | `auto` 모드의 Claude가 `git push origin --delete develop`이나 `git push origin :main`을 실행한다 | 권한 설정이 거절한다 |
| AC-8 | [문서] `docs/guide/collaboration.md`의 "AI의 권한"과 "AI가 하면 안 되는 것"을 읽는다 | 원격 작업 브랜치의 삭제 조건은 `/next`의 병합 확인과 담당자의 확인이다. `main`, 기본 브랜치, 병합하지 않은 작업의 원격 브랜치는 삭제를 금지한다 |
| AC-9 | [문서] `/next`의 "완료 처리"를 읽는다 | 병합을 확인한 티켓의 원격 작업 브랜치를 정리 대상에 보이고, 사람이 확인하면 지운다 |

## API
없음

## 데이터 변경
없음

## 정해야 할 것
없음
