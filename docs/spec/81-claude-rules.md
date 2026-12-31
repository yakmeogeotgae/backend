# Spec: 규칙 문서를 .claude/rules로 옮겨 자동으로 읽기

- 상태: 승인
- 관련: `docs/conventions.md`, `docs/testing.md`, `docs/api-design.md`, `docs/guide/doc-style.md`, `docs/guide/documents.md`, `CLAUDE.md`, `AGENTS.md` (기획 없음)

## 목표
Claude Code가 맞는 파일을 만지면 규칙 문서가 자동으로 들어오게 한다. 규칙 문서의 요구는 바꾸지 않는다. 서버의 API와 동작은 그대로다.

## 범위
- 할 것:
  - "옮기는 문서"의 표대로 문서를 옮기고 `paths`를 정한다
  - 옮긴 문서를 가리키는 문서, 스킬, 리뷰어, 코드 주석, 문서 검사의 예시를 고친다
  - "줄이는 문장"의 표대로 문장을 줄인다
- 안 할 것:
  - `docs/architecture.md`, `docs/project.md`, `docs/guide/`의 흐름, 협업, 문서 정책을 옮기는 것
  - "줄이는 문장" 밖의 요구, 키워드, 조건을 바꾸는 것
  - 구조 검사나 문서 검사의 규칙을 더하는 것
  - Claude Code가 아닌 도구를 위한 방법
  - 병합한 spec, plan, 일지, 트러블슈팅 문서의 옛 경로를 고치는 것
  - 맞는 파일을 읽지 않고 새 파일부터 쓰는 경우. 규칙은 파일을 쓴 뒤에 들어와, 처음 쓴 내용은 규칙 없이 쓰인다
  - 파일을 Glob이나 Grep으로만 보는 경우. 규칙이 들어오지 않는다
  - 리뷰어가 diff 파일만 읽는 경우. 규칙이 들어오지 않아, 리뷰어의 "함께 읽을 것"에 따라 읽는다
- 먼저 필요: 없음

## 옮기는 문서
| 지금 있는 곳 | 옮길 곳 | `paths` |
|---|---|---|
| `docs/conventions.md` | `.claude/rules/conventions.md` | `src/**/*.java`, `src/main/resources/db/migration/*.sql` |
| `docs/testing.md` | `.claude/rules/testing.md` | `src/test/**` |
| `docs/api-design.md` | `.claude/rules/api-design.md` | `src/main/java/**/*.java` |
| `docs/guide/doc-style.md` | `.claude/rules/doc-style.md` | `docs/**/*.md`, `.claude/rules/**/*.md`, `AGENTS.md`, `CLAUDE.md` |

## 줄이는 문장
| 문서 | 지금 | 바꾼 뒤 |
|---|---|---|
| `CLAUDE.md` | 코드를 쓰기 전에 아키텍처, 컨벤션, API 설계를 읽는다 | 코드를 쓰기 전에 `docs/architecture.md`를 읽는다 |
| `CLAUDE.md` | 테스트를 쓰거나 고치기 전에 테스트 규칙을 읽는다 | 지운다 |
| `AGENTS.md` | "문서를 쓰기 전"의 절: 문서를 쓰기 전에 문체를 읽는다 | 절을 지운다 |
| `.claude/skills/work/references/develop.md` | 첫 문장: spec, plan, 아키텍처, 컨벤션, API 설계, 테스트 규칙을 읽고 시작한다 | spec, plan, `docs/architecture.md`를 읽고 시작한다 |
| `.claude/skills/work/references/develop.md` | "DB 제약처럼 실제로 확인해야 하는 것은 통합 테스트로 확인한다" 항목 | 지운다 |
| `.claude/skills/work/references/develop.md` | "멈추는 경우"의 테스트를 약하게 하는 줄의 "하지 않는다" | 지우고, 원인을 가려 보고한다는 말만 남긴다 |

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | [문서] `.claude/rules/`의 네 파일을 읽는다 | 옮기기 전의 요구가 같은 키워드와 조건으로 있고, 옛 위치에는 파일이 없다 |
| AC-2 | [문서] 네 파일의 `paths`를 읽는다 | "옮기는 문서"의 표와 같다 |
| AC-3 | [문서] `AGENTS.md`, `CLAUDE.md`, `docs/`(기록 문서 제외), `.claude/`, 코드 주석, 문서 검사의 예시를 읽는다 | 옮긴 문서의 옛 경로가 없다 |
| AC-4 | [문서] `CLAUDE.md`, `AGENTS.md`, `.claude/skills/work/references/develop.md`를 읽는다 | "줄이는 문장"의 표대로다 |
| AC-5 | [문서] `.claude/skills/work/references/documents.md`, `.claude/skills/prepare/SKILL.md`, `.claude/agents/code-reviewer.md`를 읽는다 | 맞는 파일을 만지기 전에 규칙을 읽는 문장이 새 경로로 남아 있다 |
| AC-6 | [문서] `AGENTS.md`, `docs/guide/documents.md`의 "문서 종류", `.claude/rules/doc-style.md`의 "적용 범위"를 읽는다 | 네 문서의 위치가 `.claude/rules/`이고, 문체의 적용 범위에 `.claude/rules/`의 요구 문장이 있다 |
| AC-7 | [문서] `AGENTS.md`를 읽는다 | `.claude/rules/`의 파일이 맞는 파일을 만지면 Claude Code에 자동으로 들어온다는 설명이 있다 |

## API
없음

## 데이터 변경
없음

## 정해야 할 것
없음
