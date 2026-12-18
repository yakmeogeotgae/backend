# Plan: API 경로 접두어의 /api/v1 변경

- 상태: 승인
- spec: `docs/spec/248-api-path-prefix.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 컨트롤러의 주소를 확인하는 테스트를 더하고, `ApiConventionTest`의 `컨트롤러의_경로는_v1을_붙여야_열린다`를 지운다 | AC-3: 앱 API의 모든 경로가 `/api/v숫자`로 시작한다 (바꾸기 전에는 실패한다) |
| 2 | 테스트의 경로를 `/api/v1`로 바꾼다 | AC-1, AC-2: 컨트롤러, 보안, E2E의 기존 테스트 |
| 3 | `WebConfig`의 접두어 설정을 지우고, 컨트롤러와 `SecurityConfig`의 경로를 바꾼다 | AC-1, AC-2, AC-3 |
| 4 | 전체 테스트와 검사 | AC-4: `HealthCheckTest`를 고치지 않고 통과한다. AC-5: 테스트를 더하지 않고 설정의 위치로 확인한다(`SecurityConfig`, `application.yml`) |

## 구조
- 제품 코드에 새 클래스와 새 공개 메서드는 없다.
- 컨트롤러는 클래스의 `@RequestMapping`에 `/api/v1`을 적는다. 클래스의 `@RequestMapping`이 있으면 그 앞에 붙이고(예: `/api/v1/auth`), 없으면 `/api/v1`만 더한다. 메서드의 경로는 바꾸지 않는다.
- 새 테스트 클래스는 `shared/web/ApiPathTest`다. `@IntegrationTest`에서 `RequestMappingHandlerMapping`에 등록된 경로 가운데 `com.yakmeogeotgae` 패키지 컨트롤러의 것을 확인한다.
- 테스트용 컨트롤러도 접두어를 받지 않게 되므로 주소를 직접 맞춘다.
- 외부 서비스의 `/v1` 경로는 바꾸지 않는다: `KakaoClient`, `FakeKakaoServer`, `FakeFcmServer`.
- 문서(ADR-0005, `api-design.md`, `testing.md`의 예)는 승인 ①의 커밋에서 바꿨다.
