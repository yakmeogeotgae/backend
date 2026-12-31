# Plan: 프로젝트 초기 설정

- 상태: 승인
- spec: `docs/spec/9-project-setup.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | Gradle, Spring Boot 프로젝트, Lombok, 포매터 | AC-4: 규칙을 어긴 Java 파일을 넣으면 포맷 검사가 실패하고, 빼면 통과한다 |
| 2 | ArchUnit 구조 검사 | AC-3: 조건마다 어기는 코드에서 규칙이 실패한다 |
| 3 | 테스트 DB 설정, 테스트용 어노테이션, DB 비우기 | AC-5: 로컬 테스트의 DB와 스키마 설정. AC-8: `@IntegrationTest`를 쓴 테스트가 실행된다. AC-9: 남긴 데이터가 다음 테스트에 없다 |
| 4 | `BaseEntity`와 엔티티 12개 | AC-10, AC-11 |
| 5 | Flyway 마이그레이션 | AC-6, AC-7: 로컬 Docker의 PostgreSQL 18에서 CI와 같은 명령으로 먼저 확인하고, PR의 CI에서 확인한다 |
| 6 | CI (빌드, 테스트, 포맷, 마이그레이션, 비밀 값) | AC-2: PR의 CI에서 항목이 모두 실행되고 통과한다. AC-6, AC-7, AC-8: CI의 로그. AC-12: 가짜 비밀 값을 넣은 로컬 임시 저장소에서 CI와 같은 검사가 실패한다 |
| 7 | `docs/project.md`의 명령 | AC-1: 적은 명령을 로컬에서 실행한다 |
| 8 | PR의 CI가 한 번 실행된 뒤 `develop` 필수 검사 등록 (담당자 확인 뒤) | AC-13: 브랜치 보호 설정을 조회해 CI 검사가 필수인지 확인한다 |
