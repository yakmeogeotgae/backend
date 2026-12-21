# ADR-0001: 기술 스택

- 상태: 승인

## 상황
약먹었개 서버를 새 저장소에 구축한다. 기존 서버(`../server`)는 Java와 Spring으로 설정과 CI를 갖췄다.

## 결정
Java 25, Spring Boot 4.1, Gradle, Spring Data JPA, PostgreSQL 18, Flyway를 쓴다. 인증과 인가는 Spring Security를 쓴다.

## 이유
기존 서버와 같은 스택이면 해 본 설정과 CI를 참고할 수 있다.

## 버린 대안
- 언어, 버전, DB의 일부를 바꾼다. 참고할 설정이 줄어든다.

## 변경
- 2026-12-21 #253: Spring Boot의 패치 버전은 적지 않는다. 패치는 Dependabot의 PR이 올리고, 그 PR은 문서를 고치지 않는다.
- 2026-12-21: Dependabot을 쓰지 않는다. 패치 버전은 사람이 올린다.
