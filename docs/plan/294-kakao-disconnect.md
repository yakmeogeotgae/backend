# Plan: 탈퇴할 때 카카오 연결 해제

- 상태: 승인
- spec: `docs/spec/294-kakao-disconnect.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 카카오 설정에 어드민 키를 더하고 시작할 때 확인한다. `application.yml`, 테스트 설정, CI의 가짜 값을 함께 고친다 | AC-8(없음과 쓸 수 없는 문자, 메시지에 값이 없음) |
| 2 | 카카오 클라이언트가 연결 해제를 요청한다. 가짜 카카오 서버에 `/v1/user/unlink`를 더한다 | AC-2, AC-3(카카오의 답을 성공으로 해석), AC-4(401은 `DEFAULT_UNAUTHENTICATED`, 그 밖의 오류와 시간 초과는 `AUTH_PROVIDER_UNAVAILABLE`) |
| 3 | 카카오 연결 해제: Apple 회원은 건너뛰고, 실패를 경고 로그로 남긴다 | AC-3(경고 없음), AC-4(예외를 던지지 않음, 경고), AC-5, AC-7 |
| 4 | 탈퇴를 저장한 뒤 카카오 연결을 해제한다. API 문서의 설명을 고친다 | AC-1, AC-4(탈퇴가 남음), AC-6 |
| 5 | 비밀 값 유출 E2E에 카카오 회원의 탈퇴를 더한다 | AC-7 |
| 6 | 배포: `deploy/compose.yaml`, `deploy/dev/compose.yaml`, `deploy/.env.example`에 `kakao_admin_key`를 더한다 | 두 Compose의 `config`가 통과하고 서버가 `KAKAO_ADMIN_KEY`를 읽는다 |
| 7 | 런북: `secrets.md`(유출된 때, 바꾸기), `setup.md`(처음 넣기, 가짜 값), `dev-server.md`(처음 넣기, 바꾸기), `README.md`(표, 폴더 구조). 비밀 값 파일의 수를 적은 곳을 모두 맞춘다 | AC-9 |
| 8 | 실제 카카오로 확인한다(승인 ② 전). 담당자의 카카오 계정으로 연결을 만들고, 제품 코드로 연결 해제를 두 번 요청한다 | AC-1(카카오톡의 "연결된 서비스 관리"에서 앱이 사라짐), AC-3(두 번째 요청의 답이 400과 `-101`) |
| 9 | 맥미니의 운영과 개발 서버에 키 파일을 넣는다(병합 전) | 두 폴더에 파일이 있고 권한이 600이다 |

8의 키는 담당자가 만들어 노트북의 파일로 넣는다. 키와 카카오 회원번호를 대화와 저장소에 남기지 않는다.

## 구조
```
MemberController.withdraw   바뀌지 않는다
└─ MemberService.withdraw(memberId, ChooseNextLeaders, RevokeAppleToken)   트랜잭션 없음
   ├─ 1. WithdrawalManager.withdraw(memberId, nextLeaderIds) → SocialIdentity   @Transactional (바뀌지 않는다)
   ├─ 2. AppleTokenRevoker.revoke(...)   바뀌지 않는다
   └─ 3. KakaoDisconnector.disconnect(memberId, unlinked)
         └─ KakaoConnectionClient.disconnect(kakaoMemberId)   구현 계층의 인터페이스(ADR-0010)
```

- `auth/implement/KakaoDisconnector`: 구현 계층의 컴포넌트. 카카오 회원인지 보고, `KakaoConnectionClient`의 실패(`CustomException`)를 잡아 회원 id와 `errorCode`를 경고 로그로 남긴다. 예외를 밖으로 던지지 않는다.
- `auth/implement/KakaoConnectionClient`: 새 인터페이스. 이미 끊긴 연결이면 그대로 끝난다. 어드민 키가 거절되면 `DEFAULT_UNAUTHENTICATED`, 카카오를 쓸 수 없으면 `AUTH_PROVIDER_UNAVAILABLE`로 실패한다.
- `auth/external/KakaoClient`: `SocialTokenClient`와 `KakaoConnectionClient`를 구현한다.
- `auth/external/KakaoProperties`: `adminKey`를 더한다.
- `auth/dto/result/SocialIdentity`: `isKakaoAccount()`를 더한다.
- 새 DTO와 새 트랜잭션은 없다.
- 테스트: `FakeSocialTokenClients`가 `KakaoConnectionClient`의 가짜(`FakeKakaoConnectionClient`)도 등록한다. 실제 `KakaoClient` 빈을 지우면 이 인터페이스의 빈도 사라지기 때문이다.
