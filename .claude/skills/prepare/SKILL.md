---
name: prepare
description: "개발을 시작하기 전에 문서 뼈대 만들기, 비밀 값 훅 켜기, 프로젝트 설정 채우기, domain·아키텍처·ADR 작성과 승인받기, 승인 뒤 문서 PR 만들기를 한다. 사용자가 '개발 준비', '프로젝트 셋팅', '하네스 적용', '큰 그림 문서', '도메인 정리하자', '아키텍처 잡자', 'prepare', 'project setup'이라고 하면 사용한다. 티켓 하나의 spec과 plan은 work, 에픽과 티켓은 tickets를 쓴다. 빌드, 테스트, CI 설정은 첫 티켓의 일이라 여기서 하지 않는다."
---

# 개발 준비

`docs/guide/documents.md`와 `.claude/rules/doc-style.md`를 Read 도구로 읽고 시작한다. 이미 이 대화에 들어와 있는 파일은 다시 읽지 않는다.

## Workflow
1. 문서 뼈대를 확인한다. 없는 것만 만든다. **있는 파일은 덮어쓰지 않는다.** 이미 적어 둔 내용을 잃는다.
   - `docs/project.md`, `docs/architecture.md`, `.claude/rules/conventions.md`, `.claude/rules/api-design.md`, `.claude/rules/testing.md`, `.claude/rules/doc-style.md`, `docs/guide/`
   - `docs/domain/`, `docs/adr/`, `docs/spec/`, `docs/plan/`, `docs/journal/` (빈 폴더에는 `.gitkeep`)
2. Git 저장소이면 비밀 값 훅을 켠다: `git config core.hooksPath .claude/hooks`. 이미 다른 값이 있으면 바꾸지 말고 알린다. 기존 훅이 꺼질 수 있다.
3. `docs/project.md`를 채운다. 저장소에서 알 수 있는 값은 확인해 제안하고, 모르는 값은 묻는다. 아직 정할 수 없는 값은 비워 둔다. "완료 처리 방법"을 자동으로 정하면, PR의 대상이 기본 브랜치일 때도 자동으로 되는지 확인해 알린다. 도구에 따라 저장소에 설정한 특정 브랜치에서만 동작한다. 기본 브랜치가 `.claude/settings.json`의 push 차단 목록에 없으면 추가하자고 알린다.
4. 기획을 읽는다.
5. domain과 아키텍처의 초안을 쓴다. 필요한 결정은 선택지와 추천을 보이고 사람이 정한 뒤 ADR로 남긴다. 컨벤션은 사람이 주는 내용만 적는다. AI가 지어낸 규칙은 팀의 규칙이 아니다.
6. 정해야 할 것과 AI가 정한 것을 `.review/prepare.md`에 `## 절`로 나눠 짧게 쓰고, `report` 스킬로 작성한 문서와 함께 연 뒤 승인받는다. 승인하면 문서 브랜치를 push하고 PR을 만든다고 알린다. 기각되면 고쳐서 다시 요청한다.
7. 승인되면 상태를 `승인`으로 바꾼다.
8. 아래 "문서 PR"을 따른다.

## 문서 PR
티켓 브랜치는 원격의 기본 브랜치에서 만든다. 개발 준비의 문서가 거기 없으면 티켓에서 쓸 수 없다.
- 기본 브랜치는 `docs/project.md`의 값이다. 이름을 짐작하지 않는다.
- `git fetch` 뒤 원격의 기본 브랜치에서 `docs/prepare` 브랜치를 만든다. 같은 이름이 있으면 뒤에 구분하는 말을 붙인다.
- 개발 준비에서 만들거나 고친 파일만 경로를 지정해 커밋한다. 제목은 `docs: 개발 준비`다. 티켓이 없어 번호를 적지 않는다.
- 브랜치 이름을 적어 push하고, 기본 브랜치로 PR을 만든다. PR 템플릿에서 티켓 연결은 지운다.
- 라벨, 담당자, 리뷰어는 `.claude/skills/work/references/pr.md`의 "PR"과 같이 PR을 만들 때 지정한다.
- **병합은 사람이 한다.** PR을 만든 뒤의 push는 담당자의 확인을 받는다.

| 상황 | 행동 |
|---|---|
| 원격이나 원격의 기본 브랜치가 없음 | push하지 않고 알리고 물음 |
| 기본 브랜치에 없는 로컬 커밋이 있어 브랜치를 나눌 수 없거나 충돌함 | 지우거나 되돌리지 않고 알리고 물음 |
| PR을 만들 수 없음 | 알리고 물음 |

초기 설정(빌드, 테스트, CI, 비밀 값 검사, 브랜치 보호)은 첫 티켓으로 만든다. 코드를 바꾸는 일이라 티켓의 흐름으로 확인해야 한다. 다음은 `tickets` 스킬이다.
