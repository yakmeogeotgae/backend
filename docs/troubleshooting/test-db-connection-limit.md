# 테스트가 CI의 PostgreSQL 연결 한도를 넘음

- 날짜: 2026-12-03
- 관련: PR #56, #19

## 증상
PR #56의 첫 CI에서 `ApiDocsTest`의 테스트 8개가 Spring 컨텍스트를 띄우다 실패했다. Flyway의 첫 연결이 `PSQLException`이었다. 같은 실행의 다른 DB 테스트는 통과했다. 로컬 `./gradlew build`(H2)는 통과했다.

## 재현
CI와 같은 PostgreSQL 18 컨테이너(`max_connections` 100)를 로컬에 띄우고, `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD`로 테스트가 그 DB를 쓰게 했다. 서버 로그에 `sorry, too many clients already`가 21건 나왔다.

Hikari는 풀을 채우다 실패한 연결을 뒤에서 다시 시도한다. 그래서 테스트는 새 컨텍스트의 첫 연결이 한도에 걸릴 때만 실패하고, 어느 테스트가 실패하는지는 순서와 타이밍에 따라 달라진다.

## 원인
Spring은 설정이 다른 테스트마다 컨텍스트를 따로 띄워 캐시에 남긴다. 캐시된 컨텍스트마다 Hikari가 DB 연결 10개(기본값)를 붙잡는다.

외부 연동을 쓰는 테스트 클래스마다 가짜 HTTP 서버(임의 포트)와 `@DynamicPropertySource`가 있어서 컨텍스트가 클래스마다 따로 생겼다. develop은 컨텍스트 9개로 연결 90개를 썼고, PR #56의 `AppleLoginE2ETest`가 연결을 100개로 늘렸다. 연결이 한도와 같은 100개에서 실패한 까닭(예약 연결, 풀 밖의 연결)은 확인하지 않았다. 로컬의 H2에는 연결 한도가 없어서 로컬 빌드는 이 문제를 드러내지 못했다.

## 고친 방법
통합 테스트는 업무 규칙을, E2E 테스트는 시나리오를 확인하므로 실제 HTTP가 필요 없다. 외부 연동 계층 밖의 Spring 테스트가 구현 계층의 `SocialTokenClient`를 fake로 쓰게 바꿨다.

- `FakeSocialTokenClientsContextCustomizerFactory`가 모든 Spring 테스트에 같은 설정으로 fake를 넣는다. 그래서 컨텍스트가 클래스마다 갈리지 않는다.
- `FakeSocialTokenClientsResetListener`가 테스트마다 fake를 비운다.
- 가짜 HTTP 서버는 외부 연동 계층의 테스트(`KakaoClientTest`, `AppleClientTest`)만 쓴다.

바꾼 뒤 로컬 PostgreSQL에서 최대 연결은 41개였고, 새 `too many clients`는 0건이었다.

## 배운 점
- `docs/testing.md`의 "대역"과 "테스트 DB"로 옮겼다.
- PostgreSQL에서만 드러나는 테스트 실패는 로컬 PostgreSQL 컨테이너와 `TEST_DB_URL`로 재현한다. 실패한 테스트의 예외만으로는 원인이 보이지 않았고, DB 서버의 로그가 원인을 보였다.
