# Plan: 회원 탈퇴

- 상태: 승인
- spec: `docs/spec/20-member-withdrawal.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 회원의 탈퇴와 리프레시 토큰의 해지 (도메인), 마이그레이션 V7 | R-MEMBER-4의 단위 테스트. CI의 마이그레이션 확인 |
| 2 | 탈퇴의 구현 계층과 서비스 | AC-1, AC-2, AC-3, AC-4, R-AUTH-3 |
| 3 | 탈퇴 API와 API 문서 | AC-1(응답), AC-5 |
| 4 | 다시 로그인과 다시 가입 | AC-6, AC-7, R-MEMBER-5. E2E: 가입 → 탈퇴 → 재발급 거절 → 로그인 거절 → 다시 가입 |
| 5 | 동시 요청 | AC-8, AC-9: 탈퇴가 먼저 읽은 경우와 다른 요청이 먼저 읽은 경우를 순서를 고정해 확인한다 |

## 구조
서비스 `MemberService`의 호출 순서:

| 메서드 | 호출 순서 |
|---|---|
| `withdraw(회원 id)` | `WithdrawalManager.withdraw` |

- 서비스가 의존하는 구현 계층: 지금의 `ProviderTokenVerifier`, `MemberReader`, `MemberManager`, `SignUpManager`에 `WithdrawalManager`를 더한다.
- `WithdrawalManager.withdraw`: `MemberManager.withdraw` → `RefreshTokenManager.revokeAll` → `SocialAccountManager.unlink`.
- `MemberManager.withdraw`: `MemberReader.findForChange`로 회원을 읽어 탈퇴시킨다. `MemberManager.update`도 `findForChange`로 읽는다.
- `MemberReader.findForChange`: 회원의 행을 쓰기 잠금으로 읽는다. 회원이 없거나 삭제됐으면 거절한다.
- `RefreshTokenManager.revokeAll`: 회원의 리프레시 토큰을 쓰기 잠금으로 읽어, 삭제되지 않은 것을 해지한다.
- `SocialAccountManager.unlink`: 회원의 소셜 계정 행을 지운다.
- 도메인: `Member.withdraw(현재 시각)`, `RefreshToken.revoke(현재 시각)`.
- 입력 DTO와 응답 DTO는 새로 만들지 않는다. 응답은 `ApiResponse<Void>`다.
- 트랜잭션: `WithdrawalManager.withdraw`가 연다. 이 트랜잭션은 회원의 행을 먼저 잠가, 같은 회원의 탈퇴와 내 정보 변경을 한 번에 하나씩 처리한다.
