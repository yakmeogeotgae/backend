# ADR-0008: 삭제 상태를 가진 BaseEntity

- 상태: 승인

## 상황
엔티티의 공통 컬럼은 모든 테이블에 들어가 나중에 바꾸기 어렵다. 반려동물과 처방처럼 지난 기록이 남아야 하는 대상이 있고, 탈퇴한 회원의 로그인 연결 정보처럼 남으면 안 되는 정보도 있다.

## 결정
모든 엔티티는 `BaseEntity`를 상속한다. `BaseEntity`는 `id`(`Long`, IDENTITY), `createdAt`, `updatedAt`, `status`(`ACTIVE`, `DELETED`), `deletedAt`을 가진다. `BaseEntity`의 삭제는 행을 지우지 않고 `status`와 `deletedAt`을 바꾼다.

## 이유
참고 저장소의 모양과 같고, 삭제한 대상의 행과 참조가 남는다. 대신 조회마다 `ACTIVE` 조건이 필요하고, 남으면 안 되는 정보(R-AUTH-3, R-MEMBER-4)는 그 기능에서 따로 지워야 한다.

## 버린 대안
- `id`, `createdAt`, `updatedAt`만 두고 삭제 방식을 도메인마다 정한다: 필요한 테이블에만 삭제 컬럼이 생긴다. 삭제 방식이 도메인마다 달라지고, 필요해질 때 마이그레이션이 늘어난다.
