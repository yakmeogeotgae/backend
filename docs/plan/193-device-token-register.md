# Plan: 기기 토큰 등록

- 상태: 승인
- spec: `docs/spec/193-device-token-register.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 엔티티 `PushTarget`의 이름을 `DeviceToken`으로 바꾸기, 마이그레이션, `DeviceToken.register` | AC-1 |
| 2 | 등록 유스케이스 (`DeviceTokenManager.register`, `DeviceTokenService.registerDeviceToken`) | AC-1~AC-5, AC-10, AC-12 |
| 3 | 로그아웃과 해지의 이벤트 (`RefreshTokenEnded`), 기기 토큰 지우기 (`DeviceTokenManager.deleteOfRefreshToken`) | AC-6~AC-9, AC-11 |
| 4 | API와 API 문서 (`DeviceTokenController`, `DeviceTokenControllerDocs`), 공개 경로 (`SecurityConfig`) | AC-1, AC-13, AC-14 |

## 구조
`notification`에 `DeviceTokenController`, `DeviceTokenControllerDocs`, `DeviceTokenService`, `DeviceTokenManager`, `DeviceTokenRepository`를, `auth`에 이벤트 `RefreshTokenEnded(refreshTokenId)`를 새로 만든다.

`DeviceTokenService.registerDeviceToken(registerDeviceToken)`의 호출 순서:
1. `TokenVerifier.verifyRefreshToken(refreshToken)`: 서명, 만료, 종류를 확인한다
2. `DeviceTokenManager.register(refreshToken, fcmToken)`이 아래를 차례로 한다.
   1. `RefreshTokenRepository`에서 로그인을 바로 조회한다. 저장한 해시로 로그인의 행을 쓰기 잠금으로 읽는다. 없거나 끝난 로그인이면 `DEFAULT_UNAUTHENTICATED`를 던진다
   2. 찾은 로그인의 등록과, 같은 기기 토큰의 등록을 지운다
   3. `DeviceToken.register(refreshTokenId, fcmToken)`을 저장한다

로그아웃과 탈퇴의 순서:
1. `RefreshTokenManager.logout`과 `revokeAll`이 끝낸 로그인마다 `RefreshTokenEnded`를 발행한다
2. `DeviceTokenManager.deleteOfRefreshToken(refreshTokenEnded)`이 같은 트랜잭션에서 그 로그인의 등록을 지운다

- 서비스의 의존: `DeviceTokenService`는 `TokenVerifier`와 `DeviceTokenManager`다. `DeviceTokenManager`는 `RefreshTokenRepository`와 `DeviceTokenRepository`다. `AuthService`와 `WithdrawalManager`는 바꾸지 않는다.
- 입력 DTO: `RegisterDeviceToken`(`refreshToken`, `deviceToken`). `DeviceTokenRegisterRequest`가 만든다.
- 응답: `ApiResponse<Void>`.
- 트랜잭션: `DeviceTokenManager.register`와 `deleteOfRefreshToken`에 선언한다. `RefreshTokenManager.logout`과 `revokeAll`에는 이미 있다.
- 겹친 요청: 등록과 로그아웃이 같은 로그인의 행을 쓰기 잠금으로 읽어 차례로 처리된다. 등록이 먼저면 로그아웃이 지우고, 로그아웃이 먼저면 등록이 거절된다.
- 기기 토큰과 리프레시 토큰은 로그에 남기지 않는다. 로그에는 회원의 id만 남긴다.
