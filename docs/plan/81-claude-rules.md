# Plan: 규칙 문서를 .claude/rules로 옮겨 자동으로 읽기

- 상태: 승인
- spec: `docs/spec/81-claude-rules.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 네 문서를 `git mv`로 옮기고 `paths`를 더한다. 옛 경로를 가리키는 곳을 고친다 | AC-1, AC-2, AC-3, AC-5, AC-6: 옮기기 전후의 diff가 경로와 `paths`와 "적용 범위"뿐이다. 옛 경로의 검색 결과가 기록 문서뿐이다. `./gradlew build` 통과 |
| 2 | "줄이는 문장"을 줄이고 `AGENTS.md`에 설명을 더한다 | AC-4, AC-7 |
| 3 | 옮긴 파일로 새 세션에서 로딩을 확인한다 | `src/test`의 파일을 읽으면 테스트 규칙과 컨벤션이, `src/main`의 Java 파일을 읽으면 컨벤션과 API 설계가, `docs/`의 파일을 읽으면 문체가 들어온다 (`InstructionsLoaded` 훅의 기록) |
