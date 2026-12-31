# Plan: 가족 만들기와 내 가족 목록

- 상태: 승인
- spec: `docs/spec/58-family-create-list.md`

참여 기능이 아직 없다. 가족장이 아닌 구성원이 필요한 테스트는 그 구성원을 DB에 직접 넣는다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 가족 이름 값 객체 `FamilyName` (family의 도메인 계층) | R-FAMILY-6: AC-2, AC-3(0자, 공백만, 1자, 30자, 31자), AC-4(조건마다) |
| 2 | 가족 만들기 (`Family.create`, `FamilyMember`)와 마이그레이션 V6 | AC-1(만든 회원이 가족장, R-FAMILY-1), AC-8(다른 회원은 가족장이 아니다), R-FAMILY-2(같은 회원을 한 가족의 구성원으로 두 번 저장하면 DB가 거절한다) |
| 3 | 가족 만들기와 내 가족 목록 (구현·응용·인프라 계층) | AC-1(DB에 남은 값: 만든 회원이 하나뿐인 구성원, R-FAMILY-1), AC-3(거절하면 가족이 남지 않는다), AC-6, AC-7, AC-8, AC-9(구성원이 아닌 가족, 삭제된 가족, 삭제된 구성원 기록), AC-10 |
| 4 | 가족 이름 형식 검사. 회원의 닉네임 검사와 합쳐 `shared`의 `@NameFormat`과 검사기 하나로 둔다 | AC-2, AC-3(0자, 공백만, 1자, 30자, 31자), AC-4(조건마다) |
| 5 | 가족 API (family의 표현 계층) | AC-1(경로, 상태, 값의 전달, 응답의 모양), AC-3(31자의 거절과 어긋난 필드의 이름), AC-5(없음, `null`), AC-8(목록의 응답 모양), AC-10(빈 목록의 응답 모양) |
| 6 | E2E | 가입으로 받은 토큰으로 처음에는 빈 목록을 보고, 가족 둘을 만들면 목록에 둘 다 보인다 (AC-1, AC-7, AC-10) |

## 구조
- `POST /v1/families`: `FamilyController.createFamily` → `FamilyService.createFamily` → `FamilyManager.create`. 컨트롤러는 인증한 회원의 ID를 `@AuthMember`로 받는다.
- `GET /v1/families`: `FamilyController.findFamilies` → `FamilyService.findFamilies` → `FamilyReader.findJoinedBy`.
- `FamilyService`는 `FamilyReader`(조회)와 `FamilyManager`(생성)에 의존한다.
- `FamilyManager.create`가 트랜잭션을 연다. `FamilyName`을 만들고 `Family.create`를 부른 뒤 `FamilyRepository`에 저장하고, 같은 트랜잭션에서 가족장의 `FamilyMember`를 `FamilyMemberRepository`에 저장한다.
- 가족 애그리거트: `Family`가 `FamilyName`과 가족장의 회원 ID를 가진다. `FamilyMember`는 가족과 회원을 ID로 가리킨다. 둘 사이에 JPA 연관관계를 두지 않는다. 가족장인지는 `Family`가 답한다.
- 입력 DTO는 `NewFamily`(`family.application.dto`) 하나다. 이름을 담는다.
- 요청 DTO는 `FamilyCreateRequest`다. 이름 형식 검사는 `shared.web.validation`의 `@NameFormat`이다. 닉네임을 받는 요청 DTO도 이것을 쓴다.
- 응답 DTO는 `FamilyResponse`(id, 이름, 가족장 여부) 하나다. 만들기는 하나를, 목록은 배열을 돌려준다. 서비스는 `Family` 엔티티를 돌려준다.
- `family`는 다른 도메인의 클래스를 참조하지 않는다. 값 객체 `FamilyName`과 `Nickname`은 합치지 않는다.
