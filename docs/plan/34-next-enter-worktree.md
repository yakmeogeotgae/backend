# Plan: /next가 만든 워크트리에 AI가 들어가 같은 대화에서 이어서 작업하게 함

- 상태: 승인
- spec: `docs/spec/34-next-enter-worktree.md`

문서와 스킬만 바꾸므로 TDD 없이 실행으로 확인한다. 3번이 이 저장소에서 도구를 실제로 실행한다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `docs/guide/collaboration.md`의 "병렬 작업"에 `EnterWorktree`로 들어가는 문장을 더한다 | AC-5 |
| 2 | `next` 스킬의 머리말, "시작" 4단계, "워크트리에서 시작", "시작 전 확인" 표를 바꾼다 | AC-1~4 |
| 3 | 이 저장소에서 확인한다: 워크트리 안에서 `.claude/worktrees/` 밖의 다른 워크트리로 `EnterWorktree`의 `path` 전환이 되는지, 이미 있는 워크트리에 들어가는지 실행해 본다 | AC-2, AC-4 |
