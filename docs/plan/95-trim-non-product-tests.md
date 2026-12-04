# Plan: 제품 동작과 아키텍처 검사 밖의 테스트 정리

- 상태: 승인
- spec: `docs/spec/95-trim-non-product-tests.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 의존 방향 검사 6개를 `ArchitectureTest`에 두고 `ArchitectureRules`, 나머지 검사와 검사의 테스트, `archfixture`, `coversfixture`를 지운다. `build.gradle.kts`의 검사용 입력을 지운다 | AC-1, AC-4, AC-5, AC-7. 남긴 6개가 위반을 잡는지 임시 위반 코드로 한 번씩 실행해 보고 지운다 |
| 2 | `DatabaseCleanerTest`와 `TestDatabaseContextCustomizerFactoryTest`의 스키마 검증 테스트를 지우고, `Covers`의 설명을 고친다 | AC-2, AC-3, AC-5 |
| 3 | 훅과 보고 화면 스크립트의 테스트를 지우고 CI와 `docs/project.md`의 명령을 맞춘다 | AC-6. 훅과 화면 검사 스크립트를 한 번 실행해 동작을 본다 |
| 4 | 컨벤션, 테스트 규칙, 흐름 문서, 리뷰어, 개발 단계의 스킬을 맞추고 낡은 문장을 검색한다 | AC-8, AC-9, AC-10, AC-11 |

`FlywaySettingsTest`가 쓰는 `src/test/resources/migrationfixture`는 남긴다.

## 구조
`ArchitectureRules`는 검사의 테스트가 같은 규칙을 예제 코드에 걸려고 나눈 클래스다. 그 테스트가 없어지므로 규칙 6개를 `ArchitectureTest` 하나에 둔다. 검사의 이름과 규칙의 내용은 그대로다.
