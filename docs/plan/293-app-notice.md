# Plan: 최소 버전과 약관 변경 안내 조회

- 상태: 승인
- spec: `docs/spec/293-app-notice.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 설정 클래스와 결과 DTO. `application.yml`에 `app-notice`를 더하고 환경 변수 셋을 받는다. 기본값은 빈 값이다 | AC-1: 세 값이 각각 자기 필드에 간다. AC-3: 비어 있거나 공백뿐인 버전은 `null`이 된다 |
| 2 | 서비스, 컨트롤러, API 문서. `SecurityConfig`의 공개 경로에 `GET /api/v1/app-notice`를 더한다 | AC-1: 토큰 없이 200과 세 필드. AC-2: 유효하지 않은 토큰을 붙여도 200 |
| 3 | `deploy/compose.yaml`의 `server`가 세 변수를 넘긴다. 없으면 빈 값이다(`${이름:-}`). 개발 서버는 이 파일을 확장해 따로 고치지 않는다. `deploy/.env.example`에 세 변수를 더한다 | AC-4: 세 변수가 없는 환경 변수 파일로 운영과 개발 서버의 `docker compose config`가 오류 없이 끝난다. AC-3: 세 변수를 빈 값으로 두고 서버를 띄우면 `data`가 빈 객체다. AC-5: 값을 두고 다시 띄우면 새 값이 나간다 |
| 4 | 런북. 운영은 `deploy/runbook/secrets.md`의 "카카오와 Apple의 ID" 다음에, 개발 서버는 `deploy/runbook/dev-server.md`의 "비밀 값 바꾸기"에 적는다. `deploy/README.md`의 "상황마다 볼 파일"에 줄을 더한다 | AC-6 |

작업 3의 확인은 노트북에서 직접 실행해 본다. 자동 테스트를 쓰지 않는다.

## 구조
```
AppNoticeController.findAppNotice()            GET /api/v1/app-notice
└─ AppNoticeService.findAppNotice()            트랜잭션 없음. DB를 읽지 않는다
   └─ AppNoticeProperties.toAppNotice() → AppNotice
```

| 새 클래스 | 위치 | 내용 |
|---|---|---|
| `AppNoticeController`, `AppNoticeControllerDocs` | `notification/presentation` | 공개 메서드는 `findAppNotice` 하나 |
| `AppNoticeService` | `notification/application` | 공개 메서드는 `findAppNotice` 하나 |
| `AppNoticeProperties` | `notification/implement` | `@ConfigurationProperties("app-notice")` record. `iosMinimumVersion`, `androidMinimumVersion`(String), `termsChangesOn`(LocalDate). 비어 있거나 공백뿐인 버전을 `null`로 바꾼다. `toAppNotice()`가 결과 DTO를 만든다 |
| `AppNotice` | `notification/dto/result` | 결과 DTO. 필드가 응답과 같아 그대로 돌려준다. `AppNotice.of(iosMinimumVersion, androidMinimumVersion, termsChangesOn)` |

- 입력 DTO와 요청 DTO는 없다.
- `AppNoticeReader`를 두지 않는다. 설정 값 셋을 옮기기만 해서, 값을 가진 `AppNoticeProperties`가 직접 만든다. 같은 모양은 `JwtProperties.signingKey()`다.
- 새 도메인 패키지를 만들지 않고 `notification`에 둔다. 약관 변경 안내가 알림 정책(NOTI-9)에 있다. `docs/architecture.md`와 `ArchitectureTest`는 바뀌지 않는다.
