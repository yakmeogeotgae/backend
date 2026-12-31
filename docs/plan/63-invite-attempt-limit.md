# Plan: 초대 코드 입력 제한

- 상태: 승인
- spec: `docs/spec/63-invite-attempt-limit.md`

시각의 경계는 `InviteAttemptLimitTest`가 고정한 시각으로 확인한다. 다른 계층의 테스트는 틀린 입력의 시각을 과거로 넘겨 상태를 만든다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `InviteAttemptLimit`의 틀린 입력 기록과 입력 확인 (family의 도메인 계층) | AC-1, AC-2(네 번까지는 걸리지 않고 다섯 번째에 걸린다. 풀리는 시각), AC-3(9분 59초, 10분, 10분 1초), AC-4, AC-6(1초 전, 정확히, 1초 뒤), AC-7, R-FAMILY-11 |
| 2 | 부가 정보를 담는 `CustomException`과, 그 값을 `error.data`로 내보내는 전역 예외 처리기. 오류 코드 | AC-2(작업 4의 표현 계층 테스트가 확인한다) |
| 3 | `InviteCodeReader`의 코드 조회가 결과를 `Optional`로 돌려준다. 거절은 `InviteCodeVerifier`가 맡고, `InviteCodeReaderTest`의 거절 확인은 "결과 없음"의 확인이 된다 | 61:AC-4, 61:AC-8(기존 사례) |
| 4 | `InviteAttemptLimitReader`, `InviteAttemptLimitManager`, `InviteCodeVerifier`와 제한 응답 | AC-2(다섯 번째의 거절. 틀린 입력이 DB에 남는다), AC-5(걸린 회원은 쓸 수 있는 코드도 거절된다. 풀리는 시각이 그대로다), AC-8(확인과 참여의 조회가 결과 없음이면 센다. 없으면 404다), AC-9, AC-11, AC-12. 표현 계층: 제한 응답의 상태, 코드, `blockedUntil` |
| 5 | 두 유스케이스가 `InviteCodeVerifier`를 쓴다 | AC-5(참여가 거절되고 구성원 기록이 생기지 않는다), AC-10(차단된 회원과 구성원의 쓸 수 있는 코드는 세지 않는다) |
| 6 | 마이그레이션, API 문서(`FamilyControllerDocs`)의 오류 코드 | CI의 마이그레이션 확인 |

## 구조
- `POST /v1/invite-code-checks`: `FamilyController.findInvitedFamily` → `FamilyService.findInvitedFamily` → `InviteCodeVerifier.verify(memberId, code)` → `FamilyReader.find` → `FamilyReader.existsMemberForInvite`.
- `POST /v1/families/{familyId}/members`: `FamilyController.joinFamily` → `FamilyService.joinFamily` → `InviteCodeVerifier.verifyForJoin(memberId, familyId, code)` → `FamilyReader.find` → `FamilyManager.join`.
- `InviteCodeVerifier`(구현 계층)의 의존은 `InviteAttemptLimitReader`, `InviteAttemptLimitManager`, `InviteCodeReader`다. 순서는 이렇다.
  1. 회원의 입력 제한을 찾아, 있으면 입력 확인을 시킨다. 걸려 있으면 거절한다.
  2. 코드를 찾는다. 있으면 초대 코드를 돌려준다.
  3. 없으면 틀린 입력을 기록한다. 기록한 입력 제한에 입력 확인을 시키고, 걸려 있지 않으면 `DEFAULT_NOT_FOUND`로 거절한다.
- `InviteAttemptLimitManager.recordFailedAttempt(memberId, now)`는 회원의 입력 제한을 찾거나 만들어 틀린 입력을 기록하고 돌려준다.
- 트랜잭션은 `InviteAttemptLimitManager.recordFailedAttempt`만 연다. `InviteCodeVerifier`와 두 서비스 메서드에는 선언하지 않는다. 요청을 거절해도 틀린 입력이 남아야 한다.
- `FamilyService`의 의존에 `InviteCodeVerifier`가 늘고, `InviteCodeReader`는 초대 코드 보기에 남는다.
- `InviteAttemptLimit`은 회원을 ID로 가리키고, 틀린 입력의 시각을 `@ElementCollection`으로 가진다. 세는 시간, 횟수, 막는 시간은 이 클래스의 상수다.
- 새 입력 DTO와 응답 DTO는 없다.
