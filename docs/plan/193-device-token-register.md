# Plan: 기기 토큰 등록

- 상태: 승인
- spec: `docs/spec/193-device-token-register.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 액세스 토큰에서 회원과 로그인의 id를 함께 읽기 (`TokenVerifier`, `AccessTokenAuthenticationFilter`, `@AuthRefreshTokenId`) | AC-1, AC-12 |
| 2 | 엔티티 `PushTarget`의 이름을 `DeviceToken`으로 바꾸기, 마이그레이션, `DeviceToken.register` | AC-1 |
| 3 | 끝나지 않은 로그인의 조회 (`RefreshTokenReader.findLoggedIn`) | AC-10 |
| 4 | 등록 유스케이스 (`DeviceTokenManager.register`, `DeviceTokenService.registerDeviceToken`) | AC-1~AC-5, AC-10 |
| 5 | 로그아웃과 해지의 이벤트 (`RefreshTokenEnded`), 기기 토큰 지우기 (`DeviceTokenManager.deleteOfRefreshToken`) | AC-6~AC-9, AC-11 |
| 6 | API와 API 문서 (`DeviceTokenController`, `DeviceTokenControllerDocs`) | AC-1, AC-12, AC-13 |

## 구조
`notification`에 `DeviceTokenController`, `DeviceTokenControllerDocs`, `DeviceTokenService`, `DeviceTokenManager`, `DeviceTokenRepository`를, `auth`에 `RefreshTokenReader`와 이벤트 `RefreshTokenEnded(refreshTokenId)`를 새로 만든다.

`DeviceTokenService.registerDeviceToken(refreshTokenId, registerDeviceToken)`의 호출 순서:
1. `DeviceTokenManager.register(refreshTokenId, deviceToken)`이 아래를 차례로 한다.
   1. `RefreshTokenReader.findLoggedIn(refreshTokenId)`: 로그인의 행을 쓰기 잠금으로 읽는다. 로그아웃했거나 해지했으면 `DEFAULT_UNAUTHENTICATED`를 던진다
   2. 이 로그인의 등록과, 같은 기기 토큰의 등록을 지운다
   3. `DeviceToken.register(refreshTokenId, deviceToken)`을 저장한다

로그아웃과 탈퇴의 순서:
1. `RefreshTokenManager.logout`과 `revokeAll`이 끝낸 로그인마다 `RefreshTokenEnded`를 발행한다
2. `DeviceTokenManager.deleteOfRefreshToken(refreshTokenEnded)`이 같은 트랜잭션에서 그 로그인의 등록을 지운다

- 서비스의 의존: `DeviceTokenService`는 `DeviceTokenManager` 하나다. `DeviceTokenManager`는 `RefreshTokenReader`와 `DeviceTokenRepository`다. `AuthService`와 `WithdrawalManager`는 바꾸지 않는다.
- 입력 DTO: `RegisterDeviceToken`(`deviceToken`). `DeviceTokenRegisterRequest`가 만든다. 로그인의 id는 액세스 토큰에서 나온 단순한 식별자라 따로 넘긴다.
- 응답: `ApiResponse<Void>`.
- 로그인의 id: `AccessTokenAuthenticationFilter`가 인증 정보에 회원의 id와 함께 담고, 컨트롤러가 `@AuthRefreshTokenId`로 받는다. `@AuthMember`는 그대로다.
- 트랜잭션: `DeviceTokenManager.register`와 `deleteOfRefreshToken`에 선언한다. `RefreshTokenManager.logout`과 `revokeAll`에는 이미 있다.
- 겹친 요청: 등록과 로그아웃이 같은 로그인의 행을 쓰기 잠금으로 읽어 차례로 처리된다. 등록이 먼저면 로그아웃이 지우고, 로그아웃이 먼저면 등록이 거절된다.
- 기기 토큰은 로그에 남기지 않는다. 로그에는 로그인의 id만 남긴다.
