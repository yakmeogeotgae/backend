# Plan: /next가 시작할 때 메인 폴더의 develop을 최신으로 맞추기

- 상태: 승인
- spec: `docs/spec/86-sync-develop.md`

스킬만 바꾸므로 TDD 없이 실행으로 확인한다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `next` 스킬의 "Workflow" 맨 앞에 "기본 브랜치 맞추기" 절을 더하고, 머리말에 번호가 있어도 건너뛰지 않는다고 적는다. 맞추기 명령은 `git merge --ff-only --no-autostash --no-overwrite-ignore`다 | AC-1~5 |
| 2 | 임시 폴더에 만든 저장소에서 스킬의 명령을 실행한다: 뒤처짐(겹치지 않는 변경 있음), 최신, 시작 파일이 바뀜과 안 바뀜, 겹치는 변경(`merge.autoStash=true` 포함), 겹치는 Git 무시 파일, 갈라짐, 원격을 가져오지 못함, 다른 브랜치, 워크트리 폴더의 판별 | AC-1~5 |
