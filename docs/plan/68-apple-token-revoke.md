# Plan: 탈퇴할 때 Apple 토큰 해지

- 상태: 승인
- spec: `docs/spec/68-apple-token-revoke.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | Apple 설정에 Team ID, Key ID, 개인 키를 더하고 시작할 때 확인한다. 테스트 설정에 테스트 전용 키를 넣는다 | AC-9, AC-10 |
| 2 | Apple 클라이언트가 ID 토큰의 Apple 회원 ID와 앱 ID를 돌려주고, 인가 코드의 교환과 해지를 한다. 가짜 Apple 서버에 교환과 해지를 더한다 | AC-1(두 앱 ID), AC-2, AC-4(Apple 쪽 실패 조건마다), AC-8(예외의 메시지에 원문이 없음) |
| 3 | 탈퇴가 지운 소셜 계정을 돌려준다 | AC-1, AC-6의 전제 |
| 4 | Apple 토큰 해지: 카카오 회원과 값이 없는 요청은 건너뛰고, 다른 Apple 계정이면 해지하지 않고, 실패를 경고 로그로 남긴다 | AC-3(조건마다), AC-4(ID 토큰 확인 실패 포함), AC-5, AC-6, AC-8(로그) |
| 5 | 탈퇴 API가 선택 본문을 받고, 탈퇴를 저장한 뒤 해지한다. API 문서를 고친다 | AC-1, AC-3(본문 없음), AC-6, AC-7, 20:AC-1~AC-9가 그대로 통과 |
| 5-1 | 구조 검사가 외부 연동 계층의 구현 계층 record 참조를 받는다 | AC-11 |
| 6 | E2E: Apple로 가입한 회원이 인가 코드와 ID 토큰으로 탈퇴하면 해지되고, 다시 가입하면 새 회원이다 | AC-1, AC-8(DB) |

## 구조
```
MemberController.withdraw(memberId, MemberWithdrawRequest?)   본문이 없으면 빈 값
└─ MemberService.withdraw(memberId, RevokeAppleToken)   트랜잭션 없음
   ├─ 1. WithdrawalManager.withdraw(memberId) → SocialIdentity   @Transactional (지금과 같음)
   │     └─ SocialAccountManager.unlink(memberId) → 지운 계정의 SocialIdentity
   └─ 2. AppleTokenRevoker.revoke(memberId, unlinked, authorizationCode, identityToken)   memberId는 경고 로그에 남긴다
         └─ AppleAuthorizationClient (구현 계층의 인터페이스, ADR-0010)
              ├─ identify(identityToken) → AppleIdentity(Apple 회원 ID, 앱 ID)
              └─ revoke(앱 ID, authorizationCode)   교환 → 해지
```

- 입력 DTO: `member/application/dto/RevokeAppleToken`(인가 코드, ID 토큰). 요청 DTO `MemberWithdrawRequest`가 만든다.
- `auth/implement/AppleTokenRevoker`: 구현 계층의 컴포넌트. Apple 회원인지, 값이 있는지, `sub`가 같은지를 보고, `AppleAuthorizationClient`의 실패(`CustomException`)를 잡아 경고 로그로 남긴다. 예외를 밖으로 던지지 않는다.
- `auth/implement/AppleAuthorizationClient`, `AppleIdentity`: 새 인터페이스와 그 결과.
- `auth/external/AppleClient`: `SocialTokenClient`와 `AppleAuthorizationClient`를 구현한다. 클라이언트 시크릿은 요청마다 만든다.
- `auth/external/AppleProperties`: `teamId`, `keyId`, `privateKey`를 더한다.
- 테스트: `FakeSocialTokenClients`가 `AppleAuthorizationClient`의 가짜도 등록한다. 실제 `AppleClient` 빈을 지우면 이 인터페이스의 빈도 사라지기 때문이다. `FakeAppleServer`에 `/auth/token`과 `/auth/revoke`를 더한다.
