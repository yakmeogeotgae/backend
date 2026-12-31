# ADR-0004: 테스트 DB는 로컬 H2, CI PostgreSQL

- 상태: 승인

## 상황
저장소 테스트는 SQL을 실행하는 DB가 필요하다. 운영 DB는 PostgreSQL이다. H2는 PostgreSQL 문법의 일부(예: 부분 유니크 인덱스)를 읽지 못한다.

## 결정
로컬의 테스트는 H2(PostgreSQL 모드)를 쓰고 JPA가 스키마를 만든다. CI의 테스트는 PostgreSQL 18을 쓰고, Flyway가 만든 스키마를 JPA가 검증한다.

## 이유
로컬의 테스트가 Docker 없이 돌고 빠르다. 운영과 같은 DB와 스키마는 병합 전에 CI가 확인한다. 대신 로컬에서 통과한 테스트가 CI에서 실패하는 경우가 있고, PostgreSQL에만 있는 제약은 로컬에서 확인하지 못한다.

## 버린 대안
- 로컬과 CI 모두 Testcontainers의 PostgreSQL: 로컬에서 제약과 동시성을 확인한다. 로컬에 Docker가 필요하다.
