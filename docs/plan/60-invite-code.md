# Plan: 초대 코드 만들기와 다시 발급

- 상태: 승인
- spec: `docs/spec/60-invite-code.md`

참여 기능이 아직 없다. 가족장이 아닌 구성원이 필요한 테스트는 그 구성원을 DB에 직접 넣는다. 만료된 초대 코드가 필요한 테스트는 발급하는 시각을 과거로 넘겨 만든다.

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 초대 코드 `InviteCode`의 발급, 다시 발급, 쓸 수 있는지의 판단 (family의 도메인 계층) | AC-1(만료 시각이 발급하는 시각의 24시간 뒤다), AC-2(다시 발급하면 코드와 만료 시각이 새 값이다), AC-4(만료 시각의 1초 전, 만료 시각, 1초 뒤: R-FAMILY-5) |
| 2 | 코드를 만드는 `InviteCodeGenerator` (family의 구현 계층) | AC-1(시드를 고정한 난수로 만든 코드가 영문 대문자와 숫자 6자리다) |
| 3 | 마이그레이션 `V202612041124`와 `InviteCodeRepository` | R-FAMILY-4(한 가족에 초대 코드 둘을 저장하면 DB가 거절한다), R-FAMILY-9(두 가족에 같은 코드를 저장하면 DB가 거절한다) |
| 4 | 가족장 확인 `FamilyReader.findForLeader` | 가족장은 가족을 받는다, AC-6(가족장이 아닌 구성원은 403), AC-7(구성원이 아닌 회원, 없는 가족, 삭제된 가족은 404) |
| 5 | 만들기와 보기 (구현·응용 계층) | AC-1(DB에 남은 값: 코드의 형식, 만료 시각의 범위), AC-2(이전 코드가 쓸 수 있는 코드일 때와 만료된 코드일 때 각각: 그 가족의 초대 코드는 하나이고 응답한 코드다), AC-3, AC-4(만료된 코드만 있으면 빈 목록), AC-5, AC-6과 AC-7(만들기를 거절하면 초대 코드가 생기거나 바뀌지 않는다. 보기도 거절한다) |
| 6 | 초대 코드 API (family의 표현 계층) | AC-1(경로, 상태, 값의 전달, 응답의 모양), AC-3(목록의 응답 모양, `expiresAt`의 형식), AC-5(빈 목록의 응답 모양) |
| 7 | E2E | 가족을 만들고 코드를 보면 빈 목록이다. 코드를 만들면 보기에 그 코드가 있다. 다시 만들면 보기에 새 코드 하나만 있다 (AC-1, AC-2, AC-3, AC-5) |

## 구조
- `POST /v1/families/{familyId}/invite-codes`: `FamilyController.issueInviteCode` → `FamilyService.issueInviteCode` → `FamilyReader.findForLeader` → `InviteCodeManager.issue`.
- `GET /v1/families/{familyId}/invite-codes`: `FamilyController.findInviteCodes` → `FamilyService.findInviteCodes` → `FamilyReader.findForLeader` → `InviteCodeReader.findUsable`.
- `FamilyService`는 `FamilyReader`, `FamilyManager`, `InviteCodeReader`, `InviteCodeManager`에 의존한다. 컨트롤러와 서비스는 가족 도메인의 것을 그대로 쓴다.
- `FamilyReader.findForLeader(familyId, memberId)`는 가족장이 관리할 가족을 찾는다. 가족이 없거나 삭제됐으면 404다. `Family.isLeader`가 참이면 가족을 돌려준다. 아니면 `FamilyMemberRepository`로 구성원인지 조회해, 구성원이면 403, 아니면 404다.
- `InviteCodeManager.issue(familyId)`가 트랜잭션을 연다. `InviteCodeGenerator`로 코드를 만들고 `LocalDateTime.now()`로 현재 시각을 읽는다. 그 가족의 초대 코드가 있으면 `InviteCode.reissue`를 부르고, 없으면 `InviteCode.issue`로 만들어 `InviteCodeRepository`에 저장한다. 가족장 확인과 발급은 한 트랜잭션이 아니다.
- `InviteCodeReader.findUsable(familyId)`는 그 가족의 초대 코드를 찾아 `InviteCode.isUsable(now)`가 참일 때만 돌려준다. 현재 시각은 `LocalDateTime.now()`로 읽는다. 반환은 `Optional<InviteCode>`다.
- `InviteCodeGenerator`는 `SecureRandom`으로 영문 대문자와 숫자 6자리를 만든다. 테스트는 생성자에 시드를 고정한 난수를 넘긴다. 인터페이스로 나누지 않는다.
- 초대 코드 애그리거트: `InviteCode`가 가족의 ID, 코드, 만료 시각을 가진다. 가족과 JPA 연관관계를 두지 않는다. 유효 기간 24시간은 `InviteCode`가 가진다. 코드의 값 객체는 만들지 않는다.
- 입력 DTO와 요청 DTO는 없다. 요청에 본문이 없어, 컨트롤러는 인증한 회원의 ID와 경로의 가족 ID를 그대로 넘긴다.
- 응답 DTO는 `InviteCodeResponse`(코드, 만료 시각) 하나다. 만들기는 하나를, 보기는 배열을 돌려준다. `FamilyService.issueInviteCode`는 `InviteCode`를, `FamilyService.findInviteCodes`는 `List<InviteCode>`(길이 0이나 1)를 돌려준다.
