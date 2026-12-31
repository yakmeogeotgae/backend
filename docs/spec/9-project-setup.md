# Spec: 프로젝트 초기 설정

- 상태: 승인
- 관련: `docs/architecture.md`, `docs/testing.md`, ADR-0001, ADR-0002, ADR-0004, ADR-0008 (기획 없음)

## 목표
기능 개발을 시작할 수 있게 빌드, 검사, 테스트 기반을 만든다.

## 범위
- 할 것:
  - 루트 패키지 `com.yakmeogeotgae`의 Gradle, Spring Boot 프로젝트. 스택의 값은 `docs/architecture.md`를 따른다.
  - Spotless와 Eclipse 포매터, Lombok, ArchUnit 구조 검사
  - 로컬과 CI의 테스트 DB 설정, Flyway
  - 테스트용 커스텀 어노테이션과 테스트 기반
  - `BaseEntity`, 이것만 상속한 엔티티 12개, 마이그레이션
  - CI, `develop` 브랜치 보호의 필수 검사 등록
  - `docs/project.md`의 명령
- 안 할 것:
  - 공통 응답, 오류 코드, 예외 처리, ADR-0005의 설정, API 문서 도구, 시간대 설정 (#10)
  - Spring Security와 인증
  - 엔티티의 업무 필드, 연관, 업무 제약
  - 로컬에서 앱을 띄우는 설정, 배포 설정
- 먼저 필요: 없음

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 로컬에서 `docs/project.md`의 전체 검사 명령을 실행한다 | 빌드, 테스트, 구조 검사, 포맷 검사가 실행되고 통과한다. Docker가 필요 없다 |
| AC-2 | `develop`에 보내는 PR을 올리거나 `develop`이 바뀐다 | CI가 빌드, 테스트, 포맷, 마이그레이션, 비밀 값을 확인한다 |
| AC-3 | 코드가 다음 중 하나를 어긴다: 계층의 의존 방향, 응용 계층의 인프라 계층 참조 금지, 도메인 계층의 다른 계층 참조 금지, 응용 계층 클래스끼리의 호출 금지, 순환 금지 | 구조 검사가 실패한다 |
| AC-4 | Java 파일이 포매터의 결과(한 줄 120자, 4칸 공백: 티켓 담당자의 결정. record 컴포넌트의 어노테이션은 한 줄에 하나씩)와 다르다 | 포맷 검사가 실패한다 |
| AC-5 | 로컬에서 테스트를 실행한다 | PostgreSQL 모드의 H2를 쓰고, Flyway를 끄고 JPA가 스키마를 만든다 (ADR-0004) |
| AC-6 | CI에서 테스트를 실행한다 | PostgreSQL 18(ADR-0001)에서 Flyway가 만든 스키마를 쓰고, JPA의 스키마 검증이 통과한다 |
| AC-7 | CI가 마이그레이션을 확인한다 | 빈 PostgreSQL 18(ADR-0001)에 Flyway를 적용하고, 스키마 검증을 켠 앱이 시작한다 |
| AC-8 | 테스트용 커스텀 어노테이션을 쓴 테스트가 있다 | 로컬과 CI에서 실행된다 |
| AC-9 | 앞의 테스트가 DB에 데이터를 남겼다 | DB를 쓰는 다음 테스트는 빈 DB에서 시작한다 |
| AC-10 | 새 엔티티를 저장한다 | `id`, `createdAt`, `updatedAt`이 채워지고 `status`는 `ACTIVE`이며 `deletedAt`은 비어 있다 (ADR-0008) |
| AC-11 | 저장한 엔티티를 `BaseEntity`의 삭제로 삭제한다 | 행은 남고 `status`는 `DELETED`, `deletedAt`은 삭제에 넘긴 시각이다 (ADR-0008) |
| AC-12 | PR의 커밋에 비밀 값이 있다 | CI의 비밀 값 확인이 실패한다 |
| AC-13 | PR의 CI 필수 검사가 실패한다 | `develop`에 병합할 수 없다 |

## 데이터 변경
아래 테이블 12개를 만든다.

| 도메인 | 테이블 |
|---|---|
| auth | `social_account`, `device_login` |
| member | `member` |
| family | `family`, `invite_code`, `invite_attempt_limit` |
| pet | `pet` |
| medication | `medicine`, `prescription`, `dose` |
| notification | `nudge`, `push_target` |

모든 테이블의 컬럼은 같고, 다른 컬럼은 없다.

| 컬럼 | 값 | null |
|---|---|---|
| `id` | 64비트 정수. DB가 만드는 기본 키 | 안 됨 |
| `created_at` | 시각 | 안 됨 |
| `updated_at` | 시각 | 안 됨 |
| `status` | 문자열 `ACTIVE`, `DELETED` | 안 됨 |
| `deleted_at` | 시각 | 됨 |
