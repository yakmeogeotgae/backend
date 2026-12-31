# Plan: 푸시 발송 결과의 로그

- 상태: 승인
- spec: `docs/spec/301-push-result-log.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | FCM에 보낸 결과로 성공한 수도 돌려준다 | `FirebaseClientTest`: AC-3. 이미 있는 테스트 넷(정상, 등록 해제, 다른 오류, 시간 초과)이 돌려받는 값을 새 결과로 바꾸고 성공한 수를 함께 확인한다 |
| 2 | 보낼 때마다 결과 로그를 남긴다 | `NotificationSenderTest`: AC-1과 AC-4는 등록 해제의 테스트에서, AC-2는 기기가 없는 테스트에서 확인한다. AC-1의 로그는 한 줄 전체를 비교하고, AC-4는 로그에 기기 토큰과 `NOTIFICATION`의 이름들이 없는지 본다 |
| 3 | `alerts.md`의 "푸시 실패"에 오류 코드별 할 일 | AC-5. 읽어서 확인한다. `UNKNOWN`(서비스 계정의 키로 접속 토큰을 받지 못함)과 `PERMISSION_DENIED`는 `FakeFcmServer`로 한 번 재현해 코드가 맞는지 보고, 결과를 승인 ②의 보고에 적는다. 이 재현은 테스트로 남기지 않는다 |
| 4 | `monitoring.md`에 문의를 받았을 때 보는 법 | AC-6. 읽어서 확인한다. DB 조회는 임시 PostgreSQL 18에서 한 번 실행하고, 결과를 승인 ②의 보고에 적는다 |

- "푸시 실패"의 알림 규칙(`deploy/monitoring/grafana/alerting/rules.yaml`)은 `알림 발송 실패`와 `알림 작업 버림`을 찾는다. 결과 로그의 `알림 발송 - `은 여기에 맞지 않아 알림을 울리지 않는다. 문구를 바꾸면 이 규칙을 다시 본다.
- 오류 코드의 표는 `alerts.md`의 "알림마다 할 일"의 표 아래에 절을 만들어 둔다. "푸시 실패"의 행은 그 절을 가리킨다.
- #299와 #300이 같은 표의 다른 행을, #297이 `DeviceTokenManagerTest`를 고쳤다. 첫 push 전의 rebase에서 충돌하면 그쪽의 행을 그대로 둔다.

## 구조
### 호출 순서
`NotificationSender.send(memberIds, notification)`
1. 회원들의 기기 토큰을 찾는다. 없으면 0으로 결과 로그를 남기고 끝낸다.
2. `PushClient.send(notification, fcmTokens)`로 보내고 `PushResult`를 받는다.
3. 더는 쓸 수 없는 기기 토큰이 있으면 `DeviceTokenManager.deleteUnusable(fcmTokens)`로 등록을 지운다.
4. 결과 로그를 남긴다.

### 새 클래스와 바뀌는 공개 메서드
| 이름 | 하는 일 |
|---|---|
| `PushResult` (`notification/dto/result`, 결과 DTO) | `successCount`: FCM이 받은 기기의 수. `unusableTokens`: 등록을 지워야 하는 기기 토큰. 만드는 메서드는 `PushResult.of(successCount, unusableTokens)` |
| `PushClient.send(notification, fcmTokens)` | 돌려주는 값이 `List<String>`에서 `PushResult`로 바뀐다. `FirebaseClient`와 테스트의 `FakePushClient`도 같다 |

새 공개 메서드, 요청 DTO, 응답 DTO는 없다.

### 트랜잭션
지금과 같다. `NotificationSender`는 트랜잭션 밖에서 부르고, 등록을 지우는 `DeviceTokenManager.deleteUnusable`만 트랜잭션을 연다.
