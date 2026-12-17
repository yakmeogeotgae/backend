# Plan: 인증 토큰 코드 정리

- 상태: 승인
- spec: `docs/spec/212-auth-token-cleanup.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `TokenIssuer`가 발급 시각을 인자로 받고 `rid`를 담지 않는다. `builder`를 두 발급 메서드에 풀어 쓴다 | 액세스 토큰의 클레임이 회원 ID, 종류, 발급 시각, 만료 시각뿐이다 (AC-1). 만료까지의 기간은 기존 `TokenIssuerTest`가 확인한다 |
| 2 | `TokenVerifier.verify(token, TokenType)`를 공개하고 `isExpired`를 지운다 | 만료 1분 전의 토큰은 받고 만료 1분 뒤의 토큰은 거절한다. 액세스 토큰과 리프레시 토큰을 각각 확인한다 (AC-2, AC-3) |
| 3 | `Clock`을 쓰던 곳과 `ClockConfig`를 지운다. 만료된 토큰이 필요한 테스트는 지난 시각을 넘겨 발급한다 | 기존 테스트 (AC-5). `src/main`에 `Clock`과 `rid`가 없다 |
| 4 | 로그아웃의 조회를 해시 하나를 받는 `@Query`로 바꾼다 | 기존 로그아웃 테스트 (AC-4) |
| 5 | `ProviderTokenVerifier`를 `SocialTokenVerifier`로, `RefreshTokenManager`를 `TokenManager`로 바꾼다. `SocialTokenVerifier`의 생성자에 검사의 이유를 주석으로 적는다. `.claude/rules/conventions.md`의 예시를 바꾼다 | 기존 테스트 (AC-5) |
| 6 | `providerMemberId`를 `socialId`로 바꾸고 마이그레이션을 더한다 | 기존 `SocialAccountRepositoryTest`(AC-6)와 CI의 PostgreSQL 마이그레이션 확인 (AC-6) |

없어지는 확인은 세 가지다. 앞의 둘은 티켓 담당자가 승인했다(#212).
- 만료 시각 정각의 거절: 정각의 동작은 jjwt가 정한다. 시각을 고정할 수 없어 정각의 통과는 테스트하지 않는다.
- 만료 시각이 없는 토큰의 거절: 요구가 없어졌다.
- 액세스 토큰의 `rid`가 로그인의 ID와 같은지: 요구가 없어졌다. `TokenIssuerTest`, `RefreshTokenManagerTest`, `AuthServiceTokenTest`에 있다.

## 구조
서비스의 호출 순서, DTO의 묶음, 트랜잭션을 여는 곳은 바뀌지 않는다. 새 클래스는 `auth/implement`의 enum `TokenType` 하나다.

| 기존 | 바뀐 모양 |
|---|---|
| `TokenIssuer.ACCESS_TYPE`, `REFRESH_TYPE` | `TokenType.ACCESS`, `TokenType.REFRESH`. 토큰에 담는 값(`access`, `refresh`)은 그대로다 |
| `TokenIssuer.issueAccessToken(memberId, refreshTokenId)` | `issueAccessToken(memberId, now)` |
| `TokenIssuer.issueRefreshToken(memberId)` | `issueRefreshToken(memberId, now)` |
| `TokenVerifier.verifyAccessToken(token)`, `verifyRefreshToken(token)` | `verify(token, TokenType)` |
| `ProviderTokenVerifier` | `SocialTokenVerifier` |
| `RefreshTokenManager` | `TokenManager` |
| `RefreshTokenRepository.findForUpdateByRefreshTokenHashOrPreviousRefreshTokenHash(hash, hash)` | `findForUpdateByCurrentOrPreviousHash(hash)` |
| `providerMemberId`, `AppleIdentity.appleMemberId` | `socialId` |

- `now`는 `LocalDateTime`이다. `TokenManager`가 현재 시각을 한 번 읽어 두 토큰의 발급에 같은 값을 넘긴다.
- `TokenManager.issue`는 저장한 행의 ID가 필요 없어져 저장의 결과를 쓰지 않는다.
