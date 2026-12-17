# Spec: 가족의 공개 메서드가 많은 클래스 분리

- 상태: 승인
- 관련: `docs/domain/family.md`, `docs/architecture.md`의 "계층의 책임", `.claude/rules/conventions.md`의 "서비스와 구현 계층" (기획 없음)

## 목표
가족의 컨트롤러, 서비스, 구현 계층은 클래스마다 공개 메서드를 7개(담당자 결정) 이하로 가진다. 가족의 서비스는 결과를 조립하지 않는다. API의 요청, 응답, 오류 코드는 그대로다.

## 범위
- 할 것:
  - 가족의 컨트롤러, API 문서, 서비스를 가족, 구성원, 초대 코드로 나눈다
  - 가족의 조회와 변경을 맡은 구현 계층을 가족과 구성원으로 나눈다
  - 구성원 목록과 초대받은 가족의 조립을 서비스에서 구현 계층으로 옮긴다
  - 클래스의 크기의 기준을 컨벤션에 적는다
- 안 할 것:
  - 복용과 처방의 클래스를 나누는 것 (#215). 그때까지 `DoseReader`(11개)와 `PrescriptionManager`(8개)는 기준을 넘는다
  - 엔티티에 크기의 기준을 적용하는 것 (담당자 결정)
  - 가족 삭제와 초대 코드 삭제를 한 트랜잭션으로 묶는 것 (담당자 결정). 초대 코드를 지우지 못하면 지금처럼 가족만 삭제되고, 남은 코드로는 참여하지 못한다
  - 크기의 기준을 자동으로 검사하는 것
- 먼저 필요: #210 (병합됨)

## 수용 기준
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | [문서] 가족의 컨트롤러, API 문서, 서비스, 구현 계층의 클래스마다 공개 메서드를 센다 | 7개를 넘는 클래스가 없다 |
| AC-2 | 회원이 아래 표의 API를 요청한다 | 경로, 상태 코드, 응답의 필드와 값이 그대로다 |
| AC-3 | 회원이 구성원 목록을 본다 | 가족의 구성원과 각자가 가족장인지를 본다. 구성원이 아닌 회원은 `DEFAULT_NOT_FOUND`(404)로 거절한다 |
| AC-4 | 회원이 쓸 수 있는 초대 코드를 확인한다 | 초대한 가족과 이미 구성원인지를 본다. 구성원이 되지는 않는다 |
| AC-5 | [문서] 가족의 서비스의 코드를 읽는다 | 구현 계층의 결과를 모아 결과 DTO를 만드는 곳이 없다 |
| AC-6 | [문서] `.claude/rules/conventions.md`를 읽는다 | 크기의 기준의 숫자, 수준, 적용하는 클래스가 있다 |
| AC-7 | `./gradlew build`를 실행한다 | 통과한다. 지금 있는 테스트가 확인하는 거절, 응답, 저장한 값의 기대값은 그대로다 |

## API
경로, 요청, 응답, 오류 코드는 바뀌지 않는다. API 문서 화면의 묶음(태그)은 `Family` 하나에서 셋으로 바뀐다.

| 태그 | API |
|---|---|
| `Family` (가족) | `POST /v1/families`, `GET /v1/families`, `PATCH /v1/families/{familyId}`, `DELETE /v1/families/{familyId}` |
| `FamilyMember` (구성원) | `GET /v1/families/{familyId}/members`, `POST /v1/families/{familyId}/members`, `DELETE /v1/families/{familyId}/members/{memberId}`, `GET /v1/families/{familyId}/bans`, `DELETE /v1/families/{familyId}/bans/{memberId}`, `GET /v1/removal-notices`, `DELETE /v1/removal-notices/{familyId}` |
| `InviteCode` (초대 코드) | `POST /v1/families/{familyId}/invite-code`, `GET /v1/families/{familyId}/invite-code`, `POST /v1/invite-code-checks` |

## 데이터 변경
없다.
