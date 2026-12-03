---
name: next
description: "하던 일과 할 수 있는 티켓을 보여주고, 사람이 고른 티켓을 담당 지정, 겹침 점검, 워크트리 생성으로 시작하거나 이어서 한다. 사용자가 '다음 작업', '다음 티켓', '뭐 해야 해', '할 일 보여줘', '티켓 시작', '12번 할게', 'next', 'pick a ticket'이라고 하면 사용한다. 에픽과 티켓을 새로 만드는 일은 tickets, 이미 시작한 티켓을 '이어서 해'라고만 하면 work를 쓴다."
argument-hint: "[티켓 번호]"
---

# 다음 작업

티켓 번호: $ARGUMENTS (비어 있으면 목록부터 보여준다. 있거나 사용자의 말에 번호가 있으면 "목록 보여주기"와 "사람이 고른다"를 건너뛴다. "완료 처리"는 건너뛰지 않는다.)

티켓마다 워크트리 하나와 대화 하나를 쓴다. 규칙은 `docs/guide/collaboration.md`의 "병렬 작업"에 있다. 메인 폴더에서 티켓을 시작하면 워크트리를 만들고 `EnterWorktree`로 들어가, 같은 대화에서 이어서 한다.

## Workflow
### 완료 처리
내가 맡은 `진행 중` 티켓의 PR이 병합됐는지 확인한다. 병합됐으면 `docs/project.md`의 "완료 처리 방법"으로 완료하고 알린다. 끝난 티켓이 남아 있으면 뒤의 티켓이 막힌 것으로 보인다.
- 이미 완료됐으면(자동 완료 등) 바꾸지 않는다.
- 병합은 PR의 상태로 확인한다. squash 병합은 커밋 비교로 알 수 없다.
- 병합을 확인할 수 없거나 방법이 비어 있으면 바꾸지 않고 묻는다.

병합을 확인했으면 정리를 제안한다. 아래 대상을 목록으로 보이고, 사람이 확인하면 지운다.
- 그 티켓의 워크트리: `git worktree remove <경로>`. 지금 있는 폴더의 워크트리는 지우지 않는다. 커밋하지 않은 변경이 있어 실패하면 `--force`를 쓰지 않고 알린다.
- 로컬 작업 브랜치와 `backup/<번호>-*`: `git branch -D <이름>`. squash 병합은 `-d`가 병합 안 된 것으로 거절한다. 워크트리를 먼저 지운다.
- 원격 작업 브랜치: 지우지 않는다. 남은 원격 브랜치의 목록만 알리고 사람이 정하게 한다.

### 목록 보여주기
**가볍게 읽는다.** 티켓 목록, 작업 브랜치, 최근 일지의 "남은 일"만 본다. 고르기 전에 위키, domain, 코드를 읽으면 시작이 느려진다.

- 하던 일 (맨 위)
- 지난 일지의 남은 일
- 할 수 있는 티켓. 추천은 하나만, 이유는 한 줄
- 아직 못 하는 티켓과 기다리는 것
- 남이 맡은 티켓은 넣지 않는다. 팀원과 겹치지 않게 한다.
- 현재 에픽의 티켓이 다 끝났으면 `tickets` 스킬로 다음 에픽을 나누자고 제안한다.

### 사람이 고른다
AI가 스스로 골라 시작하지 않는다. 담당 지정은 팀에 보이는 일이라 사람의 선택이 필요하다.

### 시작 전 확인
현재 폴더가 이 티켓의 워크트리인지는 `git worktree list`와 현재 브랜치로 안다.

| 상황 | 행동 |
|---|---|
| 커밋하지 않은 변경이 있음 | 지우거나 되돌리지 않고 알림 |
| 이 티켓의 워크트리인데 작업 브랜치에 이 티켓의 커밋이 있음 (같은 티켓을 하던 중) | "시작"을 건너뛰고 `work`로 이어서 함 |
| 이 티켓의 워크트리인데 커밋이 없음 | "워크트리에서 시작"을 함 |
| 다른 티켓의 워크트리 | 시작하지 않고 알림. 티켓마다 대화가 하나다. 워크트리 안에서는 다른 워크트리로 `EnterWorktree`가 안 되므로, `ExitWorktree`(`keep`)로 메인 폴더에 나온 뒤나 새 대화에서 시작하라고 안내 |
| 메인 폴더가 기본 브랜치가 아니거나 작업 브랜치와 같은 이름의 브랜치가 이미 있음 | 알리고 어떻게 할지 물음 |
| 개발 준비 문서가 원격의 기본 브랜치에 없음 | 알리고 어떻게 할지 물음 |
| 다른 사람이 담당자 | 시작하지 않고 확인 |
| 먼저 끝나야 하는 티켓이 병합 안 됨 | 알리고 어떻게 할지 물음 |
| 진행 중인 브랜치나 열린 PR과 변경 경로가 겹침 | 알리고 어떻게 할지 물음 |
| PR 하나로 끝내기에 큼 | 나누자고 제안 |

### 겹침 점검
진행 중인 것은 기본 브랜치에 병합되지 않은 로컬 브랜치(`backup/*` 제외)와 열린 PR이다. 변경 경로의 겹침과 마이그레이션 번호를 알린다. 겹침이 없어도 번호는 알린다.

**변경 경로:**
```bash
git for-each-ref --format='%(refname:short)' refs/heads | grep -vE '^(backup/|<기본 브랜치>$)' | while IFS= read -r b; do
  echo "[$b]"; git diff --name-only "$(git merge-base origin/<기본 브랜치> "$b")" "$b"
done
gh pr list --state open --json number,headRefName,files --jq '.[] | "#\(.number) \(.headRefName): \([.files[].path] | join(", "))"'
```
- 워크트리의 커밋하지 않은 변경은 `git -C <경로> status --short`로 본다.
- 티켓 본문에 적힌 경로가 위 경로와 겹치면(폴더는 그 아래의 파일까지) 겹친 경로와 티켓을 알린다. 본문에 경로가 없으면 진행 중인 티켓의 변경 경로만 보인다.

**마이그레이션 번호:** 기본 브랜치, 진행 중인 브랜치, 열린 PR의 브랜치, 다른 워크트리 폴더(커밋하지 않은 spec 초안 포함)에서 쓰는 번호를 모아 가장 큰 번호의 다음을 알린다. 지금 있는 브랜치와 워크트리는 뺀다. 이 티켓이 이미 적은 번호가 다음 번호를 밀지 않게 하려는 것이다.
```bash
BASE=<기본 브랜치>
git fetch -q origin
me=$(git rev-parse --abbrev-ref HEAD); here=$(git rev-parse --show-toplevel)
numbers() {
  { echo "origin/$BASE"
    git for-each-ref --format='%(refname:short)' refs/heads | grep -vE "^(backup/|$BASE\$)" | grep -vxF "$me"
    gh pr list --state open --json headRefName --jq '.[].headRefName' | grep -vxF "$me" | sed 's#^#origin/#'
  } | while IFS= read -r ref; do
    git ls-tree -r --name-only "$ref" -- src/main/resources/db/migration 2>/dev/null | grep -oE 'V[0-9]+__'
    git grep -hoE 'V[0-9]+__' "$ref" -- docs/spec 2>/dev/null
  done
  git worktree list --porcelain | sed -n 's/^worktree //p' | grep -vxF "$here" | while IFS= read -r wt; do
    find "$wt/src/main/resources/db/migration" -name 'V*__*' 2>/dev/null | grep -oE 'V[0-9]+__'
    grep -rhoE 'V[0-9]+__' "$wt/docs/spec" 2>/dev/null
  done
}
used=$(numbers | grep -oE '[0-9]+' | sort -un)
echo "사용 중: $(echo "$used" | tr '\n' ' ')"; echo "다음 번호: V$(( $(echo "$used" | tail -1) + 1 ))"
```
알린 번호는 시작 시점의 값이다. spec을 쓸 때 `work`가 이 점검을 다시 한다.

### 시작
메인 폴더에서 하는 일이다.
1. 티켓 본문을 읽고 "겹침 점검"을 한다. 겹침이 있으면 사람의 답을 받는다. 기획, domain, 아키텍처, 코드는 워크트리에 들어간 뒤 읽는다.
2. 담당자를 사용자로 지정한다. 사람이 티켓을 고른 것이 지정해도 된다는 뜻이다. 겹침 때문에 사람이 다른 티켓을 고르면 지정하지 않는다.
3. 최신 기본 브랜치에서 워크트리와 작업 브랜치를 만든다. `--no-track`은 새 브랜치의 upstream이 기본 브랜치로 잡히지 않게 한다.
   ```bash
   git fetch origin
   git worktree add --no-track ../<저장소 폴더 이름>-<티켓 번호> -b <작업 브랜치> origin/<기본 브랜치>
   ```
   워크트리가 이미 있으면 만들지 않는다.
4. `EnterWorktree`의 `path`로 그 워크트리에 들어가 "워크트리에서 시작"으로 이어서 한다. `name`은 쓰지 않는다. `.claude/worktrees/`에 만들어 `../<저장소 폴더 이름>-<티켓 번호>` 규칙과 다르다.
   - 들어가지 못하면(도구가 없거나 실패) 워크트리의 경로와 이어서 할 방법(그 폴더에서 새 대화를 열고 `/next <티켓 번호>`)을 알리고 **멈춘다.**

### 워크트리에서 시작
워크트리에 들어간 대화(또는 그 폴더에서 연 새 대화)가 하는 일이다.
1. 티켓, 관련 기획, 관련 domain, 아키텍처, 관련 코드를 읽는다. **관련된 것만 읽는다.**
2. 티켓의 본문을 지금의 domain과 관련 ADR에 대어 본다. 티켓을 만든 뒤에 결정이 바뀌었을 수 있다. 어긋나면 어긋난 문장을 알리고 어떻게 할지 묻는다. 본문은 확인받고 고친다.
3. `work` 스킬로 이어서 한다.
