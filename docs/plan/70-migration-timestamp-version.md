# Plan: 마이그레이션 번호를 일시로 변경

- 상태: 승인
- spec: `docs/spec/70-migration-timestamp-version.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 이름 검사를 테스트로 만든다. 순수 함수의 단위 테스트와, 이 저장소의 마이그레이션 폴더를 검사하는 테스트다 | AC-1 (이 저장소의 `V1`~`V7`이 통과), AC-2 (예시 이름마다 실패하고 그 이름을 알림) |
| 2 | Flyway 설정 테스트를 쓰고(red), `application.yml`에 `spring.flyway.out-of-order: true`를 더한다 | AC-3 (먼저 적용한 늦은 일시 뒤에 이른 일시를 더해도 적용), AC-4 (빈 DB에 둘을 함께 적용) |
| 3 | ADR-0013을 쓰고, `conventions.md`에 "마이그레이션 (ADR-0013)" 절을, `architecture.md`의 "스키마 변경" 줄에 ADR 번호를 더한다 | AC-5 |
| 4 | `flow.md`의 "병렬 작업"에서 순번 규칙 둘을 지우고 같은 테이블 규칙을 더한다 | AC-6 |
| 5 | `documents.md`의 "spec"과 "정책", `testing.md`의 "추가 테스트 종류"를 고친다 | AC-5 |
| 6 | `collaboration.md`의 "Git"에 최신 기본 브랜치를 반영하지 않은 PR의 병합 금지를 더한다 | AC-7 |
| 7 | `next` 스킬의 "겹침 점검"에서 마이그레이션 번호 절차를 지운다. `work`의 `references/documents.md`(버전 구하기), `references/pr.md`(같은 테이블 확인), `references/review-and-report.md`("번호" → "버전")를 고친다 | AC-5, AC-6, AC-8 |
| 8 | 순번 규칙의 낱말을 `docs/`, `.claude/`, `AGENTS.md`, `CLAUDE.md`, 열린 티켓에서 검색해 맞춘다 | AC-9 |

## 구조
테스트에만 클래스를 더한다. 운영 코드는 `application.yml` 한 줄이다.

- `architecture/MigrationNameRules`: 파일 이름 목록을 받아 형식에 맞지 않는 이름의 목록을 돌려준다. `DocumentRules`처럼 `static violations(...)` 하나를 둔다. 형식은 `V1__`~`V7__`, 또는 `V` + 엄격하게 해석되는 `yyyyMMddHHmm` + `__` + 빈 문자열이 아닌 설명 + `.sql`이다.
- `architecture/MigrationNameRulesTest`: 위의 단위 테스트와 `src/main/resources/db/migration`을 읽는 테스트.
- `shared/FlywaySettingsTest`: `application.yml`의 `spring.flyway.out-of-order` 값으로 Flyway를 설정하고, 테스트용 메모리 H2에 테스트용 마이그레이션(`src/test/resources/migrationfixture/`)을 적용한다. 스프링 컨텍스트를 띄우지 않는다.
