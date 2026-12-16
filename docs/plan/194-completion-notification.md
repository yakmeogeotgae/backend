# Plan: 완료 알림 발송

- 상태: 승인
- spec: `docs/spec/194-completion-notification.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 알림의 제목, 본문, 종류 (`Notification.doseGiven`) | AC-1 |
| 2 | FCM 연동 (`PushClient`, `FirebaseClient`, `FirebaseProperties`), 환경 변수, CI의 시작 확인에 쓸 키 | AC-1의 요청 모양, AC-10, AC-12의 응답 해석, AC-13의 응답 해석, AC-14 |
| 3 | 받는 회원의 기기로 보내고 쓸 수 없는 기기 토큰을 지우기 (`NotificationSender`, `DeviceTokenManager.deleteUnusable`) | AC-2, AC-9, AC-12, AC-13 |
| 4 | 먹임의 이벤트 (`DoseGiven`) | AC-6, AC-7 |
| 5 | 이벤트를 받아 커밋한 뒤 다른 스레드에서 보내기 (`DoseGivenNotifier`, `AsyncConfig`) | AC-1, AC-3, AC-4, AC-5, AC-8, AC-10, AC-11 |

## 구조
`medication`에 이벤트 `DoseGiven(doseId, recorderId)`(도메인 계층)와 결과 DTO `GivenDose(familyId, petName, medicineName)`를 만든다.

`notification`에 만드는 것은 이렇다.

| 계층 | 클래스 |
|---|---|
| 도메인 | `Notification`(제목, 본문, 종류, 가족 id), `NotificationType`(`DOSE_GIVEN`) |
| 구현 | `DoseGivenNotifier`, `NotificationSender`, 인터페이스 `PushClient` |
| 외부 연동 | `FirebaseClient`, `FirebaseProperties` |

먹임을 기록하는 순서:
1. `DoseService.recordDose`는 바꾸지 않는다
2. `DoseManager.record`가 기록을 저장한 뒤, 종류가 먹임이면 `DoseGiven`을 발행한다

보내는 순서. 기록의 트랜잭션이 커밋된 뒤 다른 스레드에서 한다.
1. `DoseGivenNotifier`가 `DoseGiven`을 받는다
2. `DoseReader.findGiven(doseId)`로 `GivenDose`를, `FamilyReader.find`로 가족을, `MemberReader.find`로 기록한 회원을 찾는다
3. `FamilyReader.findMembers(familyId)`에서 기록한 회원을 빼 받는 회원을 정한다
4. `Notification.doseGiven(...)`을 만들고 `NotificationSender.send(memberIds, notification)`을 부른다. `send`는 아래를 차례로 한다
   1. `DeviceTokenRepository`에서 받는 회원들의 기기 토큰을 찾는다. 없으면 끝낸다
   2. `PushClient.send(notification, fcmTokens)`로 보내고, FCM이 더는 쓸 수 없다고 답한 기기 토큰을 돌려받는다
   3. `DeviceTokenManager.deleteUnusable(fcmTokens)`로 그 등록을 지운다

- 의존: `DoseGivenNotifier`는 `DoseReader`, `FamilyReader`, `MemberReader`, `NotificationSender`다. `NotificationSender`는 `DeviceTokenRepository`, `PushClient`, `DeviceTokenManager`다. `DoseReader`에 `PetReader`를, `DoseManager`에 이벤트 발행기를 더한다.
- `PetReader`에 처방이 가리키는 반려동물을 id로 찾는 메서드를 더한다.
- 입력 DTO와 응답 DTO: 없다.
- 트랜잭션: `DeviceTokenManager.deleteUnusable`에만 새로 선언한다. `DoseGivenNotifier`와 `NotificationSender`에는 선언하지 않는다. FCM의 응답을 기다리는 동안 트랜잭션이 열리지 않게 한다.
- `FirebaseClient`는 Firebase Admin SDK(`com.google.firebase:firebase-admin`)를 쓴다. 연결과 읽기의 시간 제한은 카카오, Apple과 같이 3초다. 기기마다의 실패는 `FirebaseClient`가 오류 코드와 수만 로그에 남긴다.
- 기기 토큰과 서비스 계정 키는 로그에 남기지 않는다. 키를 읽지 못한 예외의 원인도 남기지 않는다.
- 테스트: 외부 연동 계층 밖의 테스트는 `PushClient`의 fake를 쓴다. 소셜 로그인의 fake처럼 모든 테스트에 같은 설정으로 넣는다. `FirebaseClient`의 테스트는 SDK의 전송 부분을 가짜 서버로 돌린다. 테스트의 서비스 계정 키는 실행할 때 만든다.
