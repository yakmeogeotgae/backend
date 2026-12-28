# Plan: 이전 버전 서버로 마이그레이션 검사

- 상태: 승인
- spec: `docs/spec/323-previous-version-migration-check.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `.github/workflows/ci.yml`의 `build` 작업에 단계 더하기 | AC-1, AC-2, AC-3, AC-4, AC-5, AC-6, AC-7, AC-8 |
| 2 | `.claude/rules/conventions.md`의 "마이그레이션", `deploy/runbook/dev-server.md`의 알림 표 | AC-9 |
| 3 | `main`에 첫 버전이 나간 뒤, 그다음 PR의 CI에서 확인 | AC-2 |

## 구조
자바 코드는 바꾸지 않는다.

### 단계
`build` 작업의 "Migration check" 바로 뒤에 "Previous version check"를 더한다. 앞 단계가 PR의 마이그레이션을 적용한 DB를 그대로 쓴다. 아래를 차례로 한다.

1. `main`에 있는 git 태그 중 가장 높은 버전을 고른다. 고르는 명령은 `cd-prod.yml`과 같다. 없으면 알림(`::notice::`)을 남기고 통과한다. 태그와 `main`을 보려고 checkout의 `fetch-depth`를 0으로 바꾼다.
2. 그 버전의 이미지에서 `/app/app.jar`를 꺼낸다(`docker create`, `docker cp`). 이미지는 arm64라 CI의 amd64에서 실행하지 않고, jar만 꺼내 CI의 Java로 켠다. 패키지가 공개라 로그인하지 않는다.
3. 그 버전의 태그에 있는 `.github/scripts/ci-fake-env.sh`를 읽어 설정 값으로 쓴다. PR의 파일을 쓰면, PR이 지운 설정 값이 필요한 이전 버전이 마이그레이션과 관계없이 뜨지 않는다.
4. 앞 단계와 같은 방법(`-Dspring.context.exit=onRefresh`, `prod` 프로필, 120초 제한)으로 켠다. 뜨지 않으면 버전과 볼 규칙(`conventions.md`의 "마이그레이션")을 오류(`::error::`)로 남기고 실패한다.

- 지운 컬럼은 이전 버전의 스키마 검증(`ddl-auto: validate`)이, 이른 일시는 이전 버전의 Flyway 검증이 찾는다. 찾는 코드를 따로 쓰지 않는다.
- DB 접속 값은 앞 단계와 같다. 작업 전체의 `env`로 옮기지 않는다. 테스트가 `prod` 프로필로 돈다.

## 확인하는 방법
`main`에 버전이 없어 GitHub에서는 AC-1만 돈다. 나머지는 노트북에서 확인한다.

- 단계의 명령을 `ci.yml`에서 그대로 꺼내 리눅스 컨테이너에서 실행한다. DB는 임시 PostgreSQL 18 컨테이너다.
- 저장소는 임시로 복제한 것이고, 그 원격의 `main`과 태그를 상황마다 만든다. 이 저장소에는 태그를 만들지 않는다.
- 이전 버전의 이미지는 개발 서버의 이미지에 노트북에서만 버전의 태그를 붙인 것이다. GHCR에 올리지 않는다.
- PR의 마이그레이션은 임시 복제본에만 더하고, 그 DB에 적용한 뒤 단계를 실행한다.
- 결과는 명령과 출력으로 남겨 승인 ②에서 보인다. 작업 3은 승인 ②에서 "병합 뒤 확인"으로 알린다.
