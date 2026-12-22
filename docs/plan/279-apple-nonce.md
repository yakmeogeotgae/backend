# Plan: Apple ID 토큰의 nonce 확인

- 상태: 승인
- spec: `docs/spec/279-apple-nonce.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | Apple 클라이언트가 nonce를 받아 ID 토큰의 `nonce`와 비교한다. 가짜 Apple 서버의 ID 토큰에 기본 nonce의 해시를 넣는다 | AC-1(맞는 nonce), AC-2(없음, 공백뿐. Apple의 공개 키를 조회하지 않음), AC-3(조건마다), AC-7(예외의 메시지에 nonce가 없음) |
| 2 | 탈퇴의 ID 토큰 확인은 nonce를 보지 않는다 | AC-6: 기본 ID 토큰에 `nonce`가 생긴 뒤에도 해지 테스트가 그대로 통과 |
| 3 | 소셜 토큰 확인이 nonce를 제공자의 클라이언트에 넘긴다. 카카오 클라이언트는 쓰지 않는다 | 받은 nonce가 그 제공자의 클라이언트에 그대로 간다, AC-5 |
| 4 | 가입과 로그인의 요청 DTO와 입력 DTO에 nonce를 더하고, 두 API의 문서를 고친다 | AC-1: 두 API가 요청의 nonce를 서비스에 넘긴다 |
| 5 | E2E: 계정 여정의 맨 앞에 가입하기 전의 Apple 로그인(`MEMBER_NOT_SIGNED_UP`)을 더하고, 같은 ID 토큰과 nonce로 가입한다. 비밀 값 테스트에 nonce를 더한다 | AC-4, AC-7(로그와 DB) |

## 구조
```
AuthController.login(AuthLoginRequest)
└─ AuthService.login(LoginCredential)                               트랜잭션 없음 (지금과 같음)
   ├─ 1. SocialTokenVerifier.verify(provider, providerToken, nonce) → SocialIdentity
   │     └─ SocialTokenClient.verify(providerToken, nonce)          구현 계층의 인터페이스 (ADR-0010)
   │          ├─ AppleClient   nonce가 없으면 거절 → 서명, 발급자, 대상, 만료, nonce 확인
   │          └─ KakaoClient   nonce를 쓰지 않음
   ├─ 2. SocialAccountReader.findMemberId(identity)
   └─ 3. TokenManager.issue(memberId)

MemberController.signUp(MemberSignUpRequest)
└─ MemberService.signUp(consent, NewSocialAccount, profile)         트랜잭션 없음 (지금과 같음)
   ├─ 1. MemberManager.newMember(profile, consent)                  닉네임과 동의를 먼저 거절
   ├─ 2. SocialTokenVerifier.verify(provider, providerToken, nonce)
   └─ 3. SignUpManager.signUp(newMember, identity)                  @Transactional (지금과 같음)
```

- 새 클래스와 새 공개 메서드는 없다. `SocialTokenClient.verify`와 `SocialTokenVerifier.verify`의 인자에 `nonce`를 더한다. nonce가 없으면 `null`이다.
- 입력 DTO: `LoginCredential`과 `NewSocialAccount`에 `nonce`를 더한다. 요청 DTO `AuthLoginRequest`와 `MemberSignUpRequest`가 만든다.
- nonce가 없는 Apple 요청은 요청 DTO가 아니라 `AppleClient`가 `CustomException.validation("nonce", ...)`으로 거절한다. nonce가 필요한지는 제공자마다 다르고, 두 API에 같은 검사를 적지 않는다. 공개 키를 조회하기 전에 거절한다.
- `AppleAuthorizationClient.identify`는 바뀌지 않는다. 탈퇴만 쓰고 nonce를 보지 않는다.
- 테스트: `FakeSocialTokenClient`가 받은 nonce를 기록한다. `MemberSignUpRequestFixture`에 `nonce`를 더한다.
