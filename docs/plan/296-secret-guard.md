# Plan: 비밀 값 커밋을 미리 막는 장치 보강

- 상태: 승인
- spec: `docs/spec/296-secret-guard.md`

훅과 규칙 파일은 도구라 테스트를 쓰지 않고(`.claude/rules/testing.md`) 실행으로 확인한다. 가짜 값은 실행할 때 만들고 저장소에 두지 않는다. 확인은 저장소 밖의 임시 저장소에서 한다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `.gitleaks.toml`. `[extend] useDefault = true`에 규칙을 더한다: Discord 웹훅 주소, 접두사가 있는 Cloudflare 키(`cfk_`, `cfut_`, `cfat_`, `cfast_`), 터널 토큰(`eyJhIjoi`로 시작하는 base64), R2 키(16진수 32자`:`64자), 개인 키의 첫 줄, `sk-ant-`, `xox[abprs]-`. 백업을 푸는 키는 기본 규칙이 잡는다 | AC-1, AC-2, AC-3: 형식마다 가짜 값을 이름 없이, 이름을 붙여 넣은 파일을 모두 찾는다 |
| 2 | `.claude/hooks/pre-commit`. 파일 이름 검사는 그대로 두고, 패턴과 그 반복문을 `gitleaks git --pre-commit --staged --redact --verbose .`로 바꾼다. gitleaks가 없으면 `brew install gitleaks`를 알리고 거절한다. 첫머리의 주석을 맞춘다 | AC-1~AC-6: 임시 저장소에서 `git commit`, `git commit -a`, `git commit <경로>`가 거절된다. 출력에 가짜 값이 없다. 비밀 값이 없는 커밋은 통과한다. `PATH`에서 gitleaks를 뺀 커밋은 거절된다 |
| 3 | CI는 고치지 않는다. `gitleaks git .`이 저장소 맨 위의 `.gitleaks.toml`을 스스로 읽는다 | AC-7: CI와 같은 버전과 명령으로 전체 이력이 통과한다. 가짜 값을 커밋한 임시 저장소에서는 실패한다 |
| 4 | 노트북에 `brew install gitleaks`를 한다 | AC-5: 이 저장소에서 커밋된다 |
| 5 | 저장소 설정을 바꾼다(`gh api -X PATCH repos/yakmeogeotgae/backend`의 `security_and_analysis`). 켠 뒤 GitHub가 이력에서 찾은 알림이 있는지 본다. 알림이 있으면 담당자에게 알린다 | AC-8: `gh api repos/yakmeogeotgae/backend --jq .security_and_analysis`의 `secret_scanning`과 `secret_scanning_push_protection`이 `enabled`다 |
