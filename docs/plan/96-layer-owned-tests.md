# Plan: 계층이 맡은 것만 확인하도록 기능 테스트 정리

- 상태: 승인
- spec: `docs/spec/96-layer-owned-tests.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `.claude/rules/testing.md`의 "검증 범위"를 고침 | AC-2 |
| 2 | 구현 계층과 저장소의 판단을 옮겨 씀. 응용 계층에서 지우기 전에 한다 | AC-4 |
| 3 | 응용 계층 테스트를 spec의 표의 것만 남김 | AC-3 |
| 4 | E2E 셋을 쓰고 앞의 E2E 파일 8개를 지움 | AC-6, AC-7, AC-8 |
| 5 | 그 밖의 테스트와 안 쓰는 도우미를 지움 | AC-5 |
| 6 | 남은 확인을 불변식과 완료 조건에 대어 보고 전체 빌드 | AC-1, AC-9 |
| 7 | "더하는 테스트" 둘을 씀 | AC-10, AC-11 |
| 8 | `.claude/rules/testing.md`의 반복과 긴 설명을 정리 | AC-2 |
| 9 | 가이드의 대표 값 문장을 고치고 "대표만 남기는 정리"를 함. 끝나면 커버리지와 정책 깨뜨려 보기를 다시 함 | AC-1, AC-2, AC-12 |

## 구조
제품 코드의 클래스는 만들지 않는다. 새 테스트 파일은 아래다.

| 파일 | 방식 |
|---|---|
| `auth/implement/RefreshTokenManagerTest`, `member/implement/MemberManagerTest` | 통합 테스트(`@IntegrationTest`) |
| `e2e/FamilyJourneyE2ETest`, `e2e/AccountJourneyE2ETest`, `e2e/SecretLeakE2ETest` | E2E 테스트(`@E2ETest`) |
