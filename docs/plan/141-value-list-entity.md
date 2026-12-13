# Plan: 값의 목록 매핑을 ID를 가진 엔티티로 통일

- 상태: 승인
- spec: `docs/spec/141-value-list-entity.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 틀린 입력을 엔티티로 변경 (도메인, 구현 계층, 리포지토리, 마이그레이션) | AC-1: 구현 계층 테스트. AC-2: 기존 도메인·구현 계층·응용 계층 테스트의 사례와 기대값 유지. 마이그레이션은 CI의 PostgreSQL |
| 2 | 구조 검사 추가. 작업 1 전에 실행해 red 확인 | AC-3 |
| 3 | 컨벤션과 테스트 규칙 문서 | AC-4, AC-5 |

## 구조
서비스, `InviteCodeVerifier`, `InviteAttemptLimitReader`는 바뀌지 않는다. 입력 DTO와 응답 DTO는 없다.

- `FailedAttempt` (도메인, 테이블 `invite_attempt_failure`): `inviteAttemptLimitId`, `failedAt`. `of(inviteAttemptLimitId, failedAt)`으로 만든다. 세는 시간이 지났는지 스스로 답한다.
- `InviteAttemptLimit.recordFailedAttempt(previousAttempts, now)`: 지난 틀린 입력을 삭제 상태로 바꾸고, 남은 것과 이번 입력의 수가 5회 이상이면 풀리는 시각을 정한다.
- `FailedAttemptRepository`: 입력 제한 id의 삭제되지 않은 틀린 입력을 조회한다.
- `InviteAttemptLimitManager.recordFailedAttempt` (`@Transactional` 그대로):
  1. 회원의 입력 제한을 찾는다. 없으면 만든다.
  2. 그 입력 제한의 틀린 입력을 조회한다.
  3. 입력 제한에 틀린 입력을 기록한다.
  4. 이번 틀린 입력을 저장한다.
