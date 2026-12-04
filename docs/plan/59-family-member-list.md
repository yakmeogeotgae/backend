# Plan: 구성원 목록 보기

- 상태: 승인
- spec: `docs/spec/59-family-member-list.md`

참여, 내보내기, 가족 삭제 기능이 아직 없다. 가족장이 아닌 구성원, 삭제된 구성원 기록, 삭제된 가족이 필요한 테스트는 DB에 직접 만든다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 회원 여럿의 조회 (member의 구현·인프라 계층) | AC-1(받은 id의 회원을 모두 찾는다), AC-2(탈퇴한 회원은 찾지 않는다) |
| 2 | 구성원 목록 조회 (family의 응용·구현·인프라 계층) | AC-1(가족장이 요청, 가족장이 아닌 구성원이 요청. 구성원마다 회원 id, 닉네임, 프로필 아이콘, 가족장 여부), AC-1(닉네임을 바꾼 회원은 바꾼 값으로 보인다), AC-2(다른 가족에만 속한 회원, 구성원 기록이 삭제된 회원, 구성원 기록이 남아 있는 탈퇴한 회원), AC-3(구성원이 아닌 회원, 구성원 기록이 삭제된 회원, 없는 가족, 삭제된 가족) |
| 3 | 구성원 목록 API (family의 표현 계층) | AC-1(경로, 상태, 값의 전달, 응답의 모양) |
| 4 | 내 가족 목록의 조회 쿼리(`FamilyRepository.findJoinedBy`)가 삭제 상태를 인자로 받게 바꾼다 | 동작이 그대로다. 이미 있는 테스트(58:AC-8, 58:AC-9, 58:AC-10)가 그대로 통과한다 |
| 5 | E2E | 가입으로 받은 토큰으로 가족을 만들면 구성원 목록에 자기가 가족장으로 보이고, 다른 회원이 그 목록을 요청하면 거절된다 (AC-1, AC-3) |

## 구조
- `GET /v1/families/{familyId}/members`: `FamilyController.findMembers` → `FamilyService.findMembers` → `FamilyReader.findAsMember` → `FamilyReader.findMemberIds` → `MemberReader.findAll`. 컨트롤러는 인증한 회원의 ID를 `@AuthMember`로 받는다.
- `FamilyService`는 `FamilyReader`, `FamilyManager`, `MemberReader`(`member`의 구현 계층)에 의존한다.
- `FamilyReader.findAsMember`는 요청한 회원이 구성원인 가족을 찾는다. 가족이 없거나 삭제됐거나 요청한 회원이 구성원이 아니면 `DEFAULT_NOT_FOUND`로 거절한다.
- `FamilyReader.findMemberIds`는 그 가족의 구성원인 회원의 ID를 찾는다.
- `MemberReader.findAll`은 받은 ID의 회원 중 탈퇴하지 않은 회원을 쿼리 한 번으로 찾는다.
- 새 리포지토리 메서드는 `@Query` 없이 메서드 이름으로 쿼리를 만들고, 삭제 상태(`EntityStatus`)를 인자로 받는다. 조회는 네 번이다(요청한 회원의 구성원 기록이 있는지, 가족, 구성원 기록, 회원).
- `FamilyRepository.findJoinedBy`는 `@Query`를 그대로 두고 삭제 상태만 인자로 받는다. `FamilyReader.findJoinedBy`가 `EntityStatus.ACTIVE`를 넘긴다.
- 서비스는 응용 계층의 DTO `FamilyWithMembers`(`family.application.dto`)를 돌려준다. `FamilyWithMembers`는 `Family`와 구성원인 `Member`의 목록을 엔티티 그대로 묶는다. 값을 꺼내 담지 않는다.
- 응답 DTO는 `FamilyMemberResponse`다. `Member` 하나와 `Family`로 만든다. 응답에 담을 값은 응답 DTO가 고르고, 가족장인지는 `Family`가 답한다.
- 조회만 하므로 트랜잭션을 열지 않는다.
- `family`가 참조하는 `member`의 클래스는 `MemberReader`와 `Member`다(ADR-0014). 응용 계층은 `MemberReader`와 `Member`를, 표현 계층은 `Member`를 참조한다.
