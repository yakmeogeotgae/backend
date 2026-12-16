# Plan: 잔소리 받을 사람 목록 보기

- 상태: 승인
- spec: `docs/spec/197-nudge-recipients.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 받을 구성원과 대기의 조회 (`NudgeReader.findReceivers`) | AC-1, AC-2, AC-3, AC-4, AC-5 |
| 2 | 서비스와 API (`NudgeService`, `NudgeController`, `NudgeControllerDocs`) | AC-1의 응답 모양과 `availableAt`이 없는 것, AC-2의 응답 모양, AC-6 |

## 구조
새 클래스는 결과 DTO 하나다. 나머지는 이미 있는 클래스에 메서드를 더한다.

| 계층 | 더하는 것 |
|---|---|
| 표현 | `NudgeController.findReceivers(memberId, familyId)`, `NudgeControllerDocs`의 같은 메서드 |
| 응용 | `NudgeService.findReceivers(memberId, familyId)` |
| 구현 | `NudgeReader.findReceivers(familyId, senderId, now)` |
| 도메인 | `Member.isSameAs(memberId)` |
| DTO | 결과 `ReceiverToNudge(memberId, nickname, profileIcon, availableAt)`. 대기 중이 아니면 `availableAt`이 `null`이다. 응답과 필드가 같아 그대로 응답한다 |

`NudgeService.findReceivers`의 순서:
1. 지금 시각을 읽는다
2. `FamilyReader.findAsMember`로 요청한 회원의 가족을 찾는다
3. `NudgeReader.findReceivers`로 받을 구성원을 찾는다

`NudgeReader.findReceivers`의 순서:
1. `FamilyReader.findMembers`로 구성원을 찾고, `Member.isSameAs`로 보내는 회원을 뺀다
2. 같은 클래스의 `findWaitingReceivers`로 그중 대기 중인 구성원을 찾는다
3. 구성원마다 `ReceiverToNudge`를 만든다

- 보내기의 거절과 목록이 같은 `findWaitingReceivers`를 써, 대기의 기준이 한 곳에만 있다.
- `NudgeReader`는 `FamilyReader`를 새로 의존한다. `NudgeService`는 `NudgeReader`를 새로 의존한다.
- 쿼리는 구성원의 수와 관계없이 세 번이다: 가족, 구성원, 대기 중인 구성원.
- 새 리포지토리 메서드와 트랜잭션은 없다.
