# Spec: 비밀 값 커밋을 미리 막는 장치 보강

- 상태: 승인
- 관련: 없음

## 목표
비밀 값이 든 커밋을 push하기 전에 노트북에서 막고, 놓친 것은 GitHub가 push에서 한 번 더 막는다.

## 범위
- 할 것:
  - `pre-commit` 훅이 스테이징한 변경을 CI와 같은 gitleaks로 검사한다(담당자 결정).
  - 훅과 CI가 규칙 파일 하나(`.gitleaks.toml`)를 함께 쓴다. gitleaks의 기본 규칙에 이 프로젝트가 쓰는 값의 형식을 더한다.
  - 지금 훅이 막는데 gitleaks의 기본 규칙이 놓치는 형식(`sk-ant-oat`로 시작하는 키, `xoxs-`로 시작하는 토큰, 끝줄이 없는 개인 키)도 규칙 파일에 더한다.
  - gitleaks가 없는 컴퓨터에서는 커밋을 막는다(담당자 결정).
  - 저장소 설정에서 Secret scanning과 Push protection을 켠다.
- 안 할 것:
  - 형식이 없는 값(DB 비밀번호, `jwt_secret`, R2의 비밀 키, 접두사가 없는 옛 Cloudflare 키)이 이름 없이 값만 있으면 막지 않는다. 그 커밋은 통과한다.
  - 이름이 붙었어도 32자보다 짧은 값은 통과하는 경우가 있다(담당자 결정). 예: `DB_PASSWORD=<사람이 지은 12자>`. `openssl rand -hex 32`나 `-base64 48`로 만든 값은 막는다.
  - gitleaks의 기본 규칙이 건너뛰는 파일(`.svg`, `.pdf`, 잠금 파일, `gradlew`, `.gitleaks.toml` 등)에 든 비밀 값은 막지 않는다(담당자 결정). CI도 같다.
  - GitHub는 Discord 웹훅 주소, 백업을 푸는 키, 터널 토큰, R2 키의 형식을 모른다. 이 값이 든 push는 GitHub가 거절하지 않는다. 훅과 CI만 잡는다.
  - Push protection은 push하는 사람이 이유를 고르고 지나갈 수 있다. 막지 않는다.
  - `gitleaks:allow` 주석이나 `.gitleaksignore`로 예외를 두면 훅도 CI처럼 통과시킨다.
  - 노트북의 gitleaks와 CI의 gitleaks(8.30.1)의 버전이 달라져도 맞추지 않는다. 결과가 다를 수 있다.
  - 훅은 `core.hooksPath`를 설정한 저장소에서만 돈다. 새로 받은 저장소에서 설정을 빠뜨리면 검사하지 않는다.
- 먼저 필요: 없음

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | Discord 웹훅 주소, 백업을 푸는 키, 터널 토큰, `cfut_`나 `cfat_`로 시작하는 Cloudflare API 키, `<Access Key ID>:<Secret Access Key>` 모양의 R2 키가 든 변경을 커밋한다. 이름 없이 값만 있어도 같다 | 거절된다 |
| AC-2 | `DB_PASSWORD=<값>`, `JWT_SECRET=<값>`처럼 이름이 붙은 비밀 값이 든 변경을 커밋한다 | 거절된다 |
| AC-3 | 지금 훅이 막는 파일(`.env`, `*.pem` 등)이나 형식(개인 키, AWS, GitHub, Slack, Anthropic, Google)이 든 변경을 커밋한다 | 지금처럼 거절된다 |
| AC-4 | 비밀 값 때문에 커밋이 거절된다 | 파일과 줄과 걸린 규칙이 나오고, 값은 나오지 않는다 |
| AC-5 | 스테이징한 변경에 비밀 값이 없다 | 커밋된다 |
| AC-6 | gitleaks가 없는 컴퓨터에서 커밋한다 | 거절되고 설치 명령이 나온다 |
| AC-7 | CI의 `secret-scan`이 돈다 | AC-1의 형식도 찾는다. 지금까지의 커밋 전체는 통과한다 |
| AC-8 | [문서] 저장소 설정을 읽는다 | Secret scanning과 Push protection이 켜져 있다 |
