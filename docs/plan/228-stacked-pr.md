# Plan: 스택 PR 지원

- 상태: 승인
- spec: `docs/spec/228-stacked-pr.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `ci.yml`의 `pull_request`에서 `branches: [develop]`을 지운다 | AC-1 (이 티켓의 PR을 만든 뒤 임시 Draft PR로) |
| 2 | `check_review.py`가 대상 브랜치에서 갈라진 지점부터 센다. `code-review-data.md`의 변경 파일 설명을 맞춘다 | AC-2, AC-3 (임시 저장소에서 스크립트를 실행해서) |
| 3 | `guard.py`의 `has_source_change`가 대상 브랜치에서 갈라진 지점부터 본다 | AC-4 (임시 저장소에서 훅에 입력을 넣어서. 대상 브랜치의 기록이 없을 때의 판정이 그대로인지도 본다) |
| 4 | `collaboration.md`에 스택 PR의 규칙을 더한다 | AC-7 (읽어서) |
| 5 | `/next`의 "완료 처리", "시작 전 확인", "겹침 점검", "시작"을 고친다 | AC-8, AC-9 (읽어서) |
| 6 | `work`의 `SKILL.md`, `review-and-report.md`, `pr.md`와 `explain-diff`를 고친다. `pr.md`에 "앞 PR이 병합되면" 절을 더한다 | AC-5, AC-6 (임시 저장소에서 절차의 명령을 그대로 실행해서), AC-10 (읽어서) |

## 구조
클래스를 새로 만들지 않는다. 스크립트의 단위 테스트는 만들지 않는다.

### 대상 브랜치의 기록
- git 설정 `branch.<작업 브랜치>.gh-merge-base`에 앞 티켓의 작업 브랜치 이름을 적는다. 워크트리가 함께 쓰는 로컬 설정이라 커밋되지 않고, `git branch -D`로 브랜치를 지우면 함께 지워진다.
- 설정이 없으면 대상 브랜치는 `docs/project.md`의 기본 브랜치다.
- 읽기: `git config branch.<작업 브랜치>.gh-merge-base`
- `check_review.py`와 `guard.py`는 각각 지금 브랜치의 설정을 읽는다. 두 파일은 따로 실행되므로 공용 모듈을 만들지 않는다.
- 비교는 항상 `origin/<대상 브랜치>`로 한다. 갈라진 지점을 읽지 못할 때의 동작은 지금과 같다.

### 문서를 고치는 법
- `collaboration.md`와 스킬의 옛 문체는 #227이 바꾼다. 옛 문체로 쓴 문서에 더하는 규칙은 그 문서의 문체(굵은 "**반드시**", "**절대**")로 쓴다. 굵은 글씨가 없으면 규칙으로 읽히지 않는다.
- "대상 브랜치"의 뜻은 `collaboration.md`에만 적고, 스킬은 그 절을 가리킨다.

### `/next`
- "시작 전 확인"의 `먼저 끝나야 하는 티켓이 병합 안 됨`, `변경 경로가 겹침`: 그 티켓의 PR이 열려 있으면 "그 위에 쌓기"를 선택지로 함께 보인다.
- "시작": 쌓기를 골랐으면 `origin/<앞 작업 브랜치>`에서 워크트리를 만들고 설정을 적는다. "겹침 점검"은 앞 티켓의 브랜치와 PR을 겹침으로 알리지 않는다.
- "완료 처리": 원격 작업 브랜치를 지우기 전에 `git config --get-regexp '^branch\..*\.gh-merge-base$'`와 `gh pr list --state open --base '<이름>'`으로 그 위에 쌓인 것을 본다.

### `pr.md`
- "순서"의 3: 앞 PR이 병합되지 않았으면 `git rebase origin/<대상 브랜치>`를 한다. 병합됐으면 아래 "첫 push 전"을 한다.
- "순서"의 6: `gh pr create`에 `--base <대상 브랜치>`를 적는다.
- "앞 PR이 병합되면": 명령은 하나씩 실행하고, 실패하면 멈춘다.

첫 push 전:
```bash
git fetch origin
git merge-base origin/<앞 브랜치> HEAD                     # 갈라진 지점을 읽는다
git rebase --onto origin/<기본 브랜치> <갈라진 지점>
git config --unset branch.<작업 브랜치>.gh-merge-base
```

PR을 만든 뒤:
```bash
git fetch origin
gh pr view <앞 PR> --json state,mergeCommit                # Squash 커밋을 읽는다
git merge origin/<앞 브랜치>
git diff --quiet origin/<앞 브랜치> <Squash 커밋>          # 종료 코드 0이어야 한다
git merge -s ours <Squash 커밋>
git merge origin/<기본 브랜치>
```
- `-s ours`는 Squash 커밋을 합친 것으로 기록만 하고 내용은 바꾸지 않는다. 앞 브랜치의 끝과 Squash 커밋의 내용이 같을 때만 안전하다. 다르면 멈추고 알린다.
- develop의 브랜치 보호가 최신 기본 브랜치를 반영한 PR만 병합받으므로 둘의 내용은 같다.
- 테스트와 검사를 다시 실행하고 담당자의 확인을 받은 뒤, `gh pr edit <PR> --base <기본 브랜치>`, push, `git config --unset` 순서로 한다. 대상만 바꾸면 CI가 돌지 않아서, push를 대상 변경 뒤에 한다.

### `work`의 `SKILL.md`
- 단계 표의 "이 브랜치의 PR이 있음": 앞 PR이 병합됐으면 `pr.md`의 "앞 PR이 병합되면"을 하자고 제안한다.

### AC-1의 확인
담당자가 정한 방법이다. 이 티켓의 PR을 만든 뒤에 한다.
1. 작업 브랜치에서 임시 브랜치 `ci/228-stack-check`를 만들어 빈 커밋 하나를 push한다.
2. 대상을 이 티켓의 작업 브랜치로 한 Draft PR을 만든다.
3. `build`와 `secret-scan`이 도는지 보고 PR에 결과를 적는다.
4. Draft PR을 닫고 임시 브랜치를 로컬과 원격에서 지운다.
