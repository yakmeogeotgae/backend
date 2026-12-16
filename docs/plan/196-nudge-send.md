# Plan: 잔소리 보내기

- 상태: 승인
- spec: `docs/spec/196-nudge-send.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 마이그레이션, 엔티티 `Nudge`와 `NudgeReceiver`, `NudgePhrase` | AC-3의 문구, AC-6, AC-7, AC-8, AC-13 |
| 2 | 잔소리를 보낼 복용의 조회 (`DoseReader.findToNudge`) | AC-10, AC-12, AC-9의 먼저 남긴 기록 |
| 3 | 복용과 받는 사람의 확인 (`NudgeValidator`), 대기 중인 구성원의 조회 (`NudgeReader`) | AC-9, AC-11, AC-14, AC-17, AC-18, AC-19, AC-20, AC-21 |
| 4 | 잔소리의 저장과 겹친 요청의 처리 (`NudgeManager`) | AC-20의 저장되지 않음, AC-22 |
| 5 | 푸시의 제목, 본문, 데이터 (`Notification.nudge`, `NotificationType.NUDGE`)와 발송 (`NudgeNotifier`) | AC-1, AC-2, AC-3, AC-4 |
| 6 | 서비스와 API (`NudgeService`, `NudgeController`, `NudgeControllerDocs`) | AC-1, AC-5, AC-15, AC-16, AC-23 |

## 구조
`notification`에 더하는 것은 이렇다.

| 계층 | 더하는 것 |
|---|---|
| 표현 | `NudgeController`, `NudgeControllerDocs` |
| 응용 | `NudgeService.sendNudge(memberId, familyId, doseId, newNudge)` |
| 구현 | `NudgeManager`, `NudgeReader`, `NudgeValidator`, `NudgeNotifier` |
| 도메인 | `Nudge`(받는 간격 10분을 가진다), `NudgeReceiver`, `NudgePhrase`. `NotificationType`에 `NUDGE`, `Notification`에 정적 팩토리 메서드 `nudge` |
| 인프라 | `NudgeRepository`, `NudgeReceiverRepository` |
| DTO | 요청 `NudgeSendRequest(receiverIds, phrase)`, 입력 `NewNudge(receiverIds, phrase)`, 결과 `WaitingReceiver(memberId, nickname, availableAt)`. 응답 DTO는 없다 |

다른 도메인에 더하는 것은 이렇다.

| 도메인 | 더하는 것 |
|---|---|
| `medication` | `DoseReader.findToNudge(familyId, doseId)`와 그 조회. 결과 DTO `DoseToNudge(doseId, familyId, scheduledAt, petName, prescriptionEnded, record)`. `record`는 `DoseRecordSummary`이고 기록이 없으면 `null`이다 |
| `family` | `FamilyReader.findInTurn(familyId)`. 가족의 행을 쓰기 잠금으로 읽는다 |
| `shared` | `ErrorCode`에 `NUDGE_PRESCRIPTION_ENDED`, `NUDGE_NOT_OPEN`, `NUDGE_CLOSED`, `NUDGE_RECEIVER_WAITING` |

`NudgeService.sendNudge`의 순서:
1. 지금 시각을 읽는다
2. `FamilyReader.findAsMember`로 보내는 회원의 가족을 찾는다
3. `DoseReader.findToNudge`로 복용을 찾는다
4. `NudgeManager.send(dose, senderId, newNudge, now)`로 확인하고 저장한다
5. `NudgeNotifier.notifyNudge(dose, senderId, newNudge)`로 푸시를 맡긴다

`NudgeManager.send`의 순서. `@Transactional`을 선언한다:
1. `NudgeValidator`로 복용을 확인한다: 기록, 처방의 종료
2. `Nudge.send(...)`로 잔소리를 만든다. 보낼 수 있는 시간과 받는 사람에 자신이 없는지는 `Nudge`가 확인한다. 받는 사람은 검사만 하고 갖지 않는다
3. `FamilyReader.findInTurn`으로 같은 가족의 겹친 요청을 차례로 처리한다
4. `NudgeValidator`로 받는 사람을 확인한다: 구성원, 대기 중. 대기 중인 구성원은 `NudgeReader`가 찾는다
5. `Nudge`와 `NudgeReceiver`를 저장한다

- 가족의 행을 잠그는 이유: 처음 받는 사람에게는 잠글 잔소리의 행이 없다. 행 하나만 잠가, 받는 사람이 여럿이어도 잠그는 순서가 엇갈리지 않는다. FCM을 부르기 전에 트랜잭션이 끝나 잠금이 짧다.
- `NudgeService.sendNudge`에는 `@Transactional`을 선언하지 않는다. 4가 커밋된 뒤에 5가 실행되어, 저장되지 않은 잔소리의 푸시가 가지 않는다.
- `NudgeNotifier.notifyNudge`는 `@Async("notificationExecutor")`다. `FamilyReader.find`로 가족을, `MemberReader.find`로 보낸 사람을 찾고, `Notification`을 만들어 `NotificationSender.send`를 부른다.
- 비동기 작업이 실패하면 인자가 로그에 남는다. `DoseToNudge`의 `toString`은 반려동물 이름과 기록을 뺀다.
- 의존: `NudgeService`는 `FamilyReader`, `DoseReader`, `NudgeManager`, `NudgeNotifier`다.
- 테스트: AC-22는 실제 DB에서 두 스레드로 확인한다.
