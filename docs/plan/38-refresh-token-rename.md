# Plan: 기기 로그인을 리프레시 토큰으로 이름 변경

- 상태: 승인
- spec: `docs/spec/38-refresh-token-rename.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | domain(auth, notification), ADR-0009, architecture의 용어를 바꾼다 | 없음 (문서) |
| 2 | 마이그레이션 V3를 더한다 (테이블과 제약 이름) | CI의 PostgreSQL 마이그레이션 확인 (AC-5, AC-6) |
| 3 | 엔티티, 저장소, 매니저, 메서드, 클레임 `did`를 `rid`로 바꾼다 | AC-3 |
| 4 | 테스트의 이름과 참조를 새 이름으로 바꾼다. 검증은 그대로 둔다 | AC-1, AC-2, AC-4 |

## 구조
새 클래스는 없다. 이름의 대응은 아래와 같다.

| 기존 | 새 이름 |
|---|---|
| `DeviceLogin` | `RefreshToken` |
| `DeviceLoginRepository` | `RefreshTokenRepository` |
| `DeviceLoginManager` | `RefreshTokenManager` |
| `DeviceLoginManager.start` | `RefreshTokenManager.issue` |
| `TokenIssuer.DEVICE_LOGIN_ID`(`did`) | `REFRESH_TOKEN_ID`(`rid`) |
| `device_login` | `refresh_token` |
