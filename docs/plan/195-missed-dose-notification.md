# Plan: 미복용 알림 발송

- 상태: 승인
- spec: `docs/spec/195-missed-dose-notification.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 지금 알릴 복용의 예정 시각 (`Dose.scheduledAtsToRemind`) | AC-5, AC-6 |
| 2 | 알릴 복용의 조회 (`DoseReader.findToRemind`) | AC-3, AC-8, AC-9, AC-10, AC-11, AC-12 |
| 3 | 알림의 제목, 본문, 종류, 데이터 (`Notification`, `NotificationType`, `DoseUnit`의 표기, `FirebaseClient`) | AC-1, AC-2, AC-5의 문구와 데이터 |
| 4 | 가족과 예정 시각으로 묶어 가족 전원에게 보내기 (`DoseReminderNotifier`, `DoseReminderSender`) | AC-1, AC-2, AC-7, AC-13, AC-14 |
| 5 | 1분마다 실행 (`DoseReminderScheduler`), `PetService.sendPetToStar`의 NOTE 삭제 | AC-4 |

## 구조
`medication`에 더하는 것은 이렇다.

| 계층 | 더하는 것 |
|---|---|
| 도메인 | `Dose.scheduledAtsToRemind(now)`: 지금 분에 알릴 복용의 예정 시각. 지금 분과, 지금 놓침이 되는 예정 시각이다. 뒤의 것은 지금이 그 복용의 기록 마감이거나 그 뒤이면 뺀다. `DoseUnit`에 한국어 표기 |
| 인프라 | `DoseRepository`에 예정 시각의 목록으로 기록 없는 복용을 찾는 조회. 처방은 진행 중이고, 복용, 처방, 반려동물, 가족은 삭제되지 않은 것이다 |
| 구현 | `DoseReader.findToRemind(now)` |
| DTO | 결과 DTO `DoseToRemind(doseId, familyId, scheduledAt, progressStatus, petName, medicineName, amount, unit)`. `unit`은 한국어 표기다 |

`notification`에 더하는 것은 이렇다.

| 계층 | 더하는 것 |
|---|---|
| 표현 | `DoseReminderScheduler` |
| 구현 | `DoseReminderNotifier`, `DoseReminderSender` |
| 도메인 | `NotificationType`에 `DOSE_DUE`, `DOSE_MISSED`. `Notification`에 예정 시각과 복용 id(둘 다 없는 경우가 있다), 정적 팩토리 메서드 `doseDue`, `dosesDue`, `dosesMissed` |

보내는 순서:
1. `DoseReminderScheduler`가 매분 20초에 지금 시각을 읽어 `DoseReminderNotifier.notifyReminders(now)`를 부른다. 시각을 넘겨, 테스트가 고정한 시각으로 확인한다
2. `DoseReminderNotifier`가 `DoseReader.findToRemind(now)`로 알릴 복용을 찾는다
3. 가족 id와 예정 시각이 같은 것끼리 묶어, 묶음마다 `DoseReminderSender.send(familyId, doses)`를 부른다. `send`는 `@Async`로 공용 실행기(`applicationTaskExecutor`)에서 실행한다
4. `DoseReminderSender`가 `FamilyReader.find`로 가족을, `FamilyReader.findMembers`로 구성원을 찾고, `Notification`을 만들어 `NotificationSender.send(memberIds, notification)`을 부른다

- 20초에 실행하는 이유: 오늘의 복용은 0시 0분 10초에 만든다(`DoseScheduler`). 정각에 실행하면 0시의 복용을 찾지 못한다. 스케줄 작업은 한 스레드에서 차례로 실행해, 만드는 일이 10초를 넘으면 알림이 기다린다.
- 공용 실행기를 쓰는 이유: 알림 전용 실행기는 대기열 100개가 차면 작업을 버린다. 같은 시각에 알릴 가족이 110을 넘으면 일부 가족이 알림을 받지 못한다. 공용 실행기는 대기열 1000개가 차면 스케줄 스레드가 직접 보낸다. 이 스레드는 DB 연결을 쥐고 있지 않다.
- 가족마다 작업을 나누는 이유: 한 가족의 실패가 다른 가족에 번지지 않는다. 실패는 `AsyncExceptionHandler`가 인자와 함께 로그에 남긴다.
- 의존: `DoseReminderNotifier`는 `DoseReader`, `DoseReminderSender`다. `DoseReminderSender`는 `FamilyReader`, `NotificationSender`다.
- 입력 DTO와 응답 DTO: 없다.
- 트랜잭션: 새로 선언하지 않는다. FCM의 응답을 기다리는 동안 트랜잭션이 열리지 않는다.
- 테스트: 스케줄 작업은 테스트에서 꺼져 있다. AC-4는 `DoseScheduler`와 `DoseReminderScheduler`의 cron으로 계산한 다음 실행 시각의 순서와 분으로 확인한다.
