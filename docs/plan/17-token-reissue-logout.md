# Plan: 토큰 재발급과 로그아웃

- 상태: 승인
- spec: `docs/spec/17-token-reissue-logout.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `AccessTokenVerifier`를 `TokenVerifier`로 바꾸고 리프레시 토큰의 확인을 더한다 | AC-4(JWT 아님, 서명 다름, 서명 없음, 액세스 토큰), AC-5. 기존 액세스 토큰 확인 테스트는 그대로 통과한다 |
| 2 | `TokenIssuerTest`의 리프레시 토큰 테스트가 `did` 대신 `rid` 클레임이 없는지를 확인하게 한다 | 리프레시 토큰은 `rid` 클레임을 담지 않는다 |
| 3 | 리프레시 토큰의 재발급과 로그아웃, 직전 해시, 마이그레이션 V5 | R-AUTH-4, R-AUTH-5의 단위 테스트. CI의 마이그레이션 확인 |
| 4 | 재발급: 구현 계층, 서비스, API, 공개 경로 | AC-1, AC-2, AC-3, AC-4(저장한 해시 없음), R-AUTH-2 |
| 5 | 로그아웃: 구현 계층, 서비스, API, 공개 경로 | AC-6, AC-7, AC-8, AC-9, AC-10, AC-11, R-AUTH-2. 직전보다 앞선 토큰과 맞지 않는 값의 로그아웃은 테스트하지 않는다 |
| 6 | 동시 요청 | AC-12: 재발급이 먼저 읽은 경우와 로그아웃이 먼저 읽은 경우를 순서를 고정해 확인하고, 동시에 보내 로그인이 끝난 것을 확인한다. AC-13: 동시에 보내 성공이 정확히 1건인 것을 확인한다 |
| 7 | 로그와 E2E | AC-14. E2E: 로그인 → 재발급 → 로그아웃 → 재발급 거절 |

## 구조
서비스 `AuthService`의 호출 순서:

| 메서드 | 호출 순서 |
|---|---|
| `reissue` | `TokenVerifier.verifyRefreshToken` → `RefreshTokenManager.reissue` |
| `logout` | `RefreshTokenManager.logout` |

- 서비스가 의존하는 구현 계층: 지금의 `ProviderTokenVerifier`, `SocialAccountReader`, `RefreshTokenManager`에 `TokenVerifier`를 더한다.
- `TokenVerifier`: `verifyAccessToken`, `verifyRefreshToken`. 서명, 만료, 종류를 확인하고 회원 ID를 돌려준다. 보안 필터는 `verifyAccessToken`을 부른다.
- `RefreshTokenManager.reissue`: 지금 토큰의 해시로 로그인을 읽고, 새 토큰 둘을 발급하고, 해시를 교체한다.
- `RefreshTokenManager.logout`: 지금 해시나 직전 해시가 맞는 로그인을 읽어 끝낸다. 없으면 아무것도 하지 않는다. 서명과 만료는 확인하지 않는다.
- 도메인 `RefreshToken`: `reissue(새 해시)`, `logout(현재 시각)`.
- 입력 DTO: `ReissueRefreshToken`, `LogoutRefreshToken`.
- 요청 DTO: `AuthReissueRequest`, `AuthLogoutRequest`. 응답 DTO: `ReissueResponse`. 로그아웃은 `ApiResponse<Void>`다.
- 트랜잭션: `RefreshTokenManager.reissue`와 `logout`이 연다. 두 메서드는 로그인의 행을 쓰기 잠금으로 읽어, 같은 로그인의 요청을 한 번에 하나씩 처리한다.
