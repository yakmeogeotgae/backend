# Plan: push와 PR 생성의 확인 창 제거

- 상태: 승인
- spec: `docs/spec/100-remove-push-pr-prompts.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `.claude/settings.json`에서 `permissions.ask`를 지운다 | AC-3, AC-4: `git diff 'origin/develop' -- .claude/settings.json`에 `ask`의 삭제만 있다 |
| 2 | 임시 저장소(원격은 로컬 bare 저장소)에 설정과 훅을 복사해 `claude -p`(`auto` 모드)로 push와 PR 생성을 시킨다 | AC-1, AC-2: 권한 설정이 묻지 않는다. 지우기 전의 설정으로는 같은 명령을 묻는 것도 한 번 본다 |
| 3 | 권한 설정이 push나 PR 생성 전에 묻는다고 적은 곳을 검색해 맞춘다 | AC-5 |
| 4 | `./gradlew build`를 실행한다 | AC-6 |
| 5 | 임시 저장소에서 `claude -p`(`auto` 모드)로 기본 브랜치의 원격 삭제를 `--dry-run`으로 시킨다 | AC-7 |
| 6 | `docs/guide/collaboration.md`의 두 곳과 `/next`의 "완료 처리"를 고친다 | AC-8, AC-9 |
