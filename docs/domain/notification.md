# 알림 (notification)

- 상태: 승인

## 용어
| 한국어 | 영어 | 뜻 |
|---|---|---|
| 알림 | `Notification` | 회원의 기기에 보내는 푸시 |
| 미복용 알림 | `DoseReminder` | 처리하지 않은 복용을 먹이라는 알림 |
| 완료 알림 | `DoseGivenNotification` | 다른 구성원이 먹였다고 알리는 알림 |
| 늦은 기록 알림 | `LateRecordNotification` | 놓친 복용을 나중에 기록했다고 알리는 알림 |
| 건너뛰기 알림 | `DoseSkippedNotification` | 다른 구성원이 복용을 건너뛰었다고 알리는 알림 |
| 취소 알림 | `RecordCanceledNotification` | 기록을 취소했다고 알리는 알림 |
| 새 구성원 알림 | `FamilyJoinedNotification` | 새 구성원의 참여를 알리는 알림 |
| 잔소리 | `Nudge` | 구성원이 다른 구성원을 재촉하는 알림 |
| 알림을 받는 기기 | `PushTarget` | 알림을 보낼 대상인 기기 |

중복 기록 안내와 내보내진 사람 안내는 알림이 아니다.

## 관계
- 알림을 받는 기기는 리프레시 토큰에 딸린다.
- 잔소리 하나는 복용 하나를 가리키고, 보낸 구성원 하나와 받는 구성원을 한 명 이상 가진다.

## 애그리거트
### 잔소리 (`Nudge`, 루트: 잔소리)
속성과 행위는 정하지 않았다.

#### 규칙
- R-NOTI-4: 잔소리는 보낼 수 있는 복용과 시간에, 자신이 아닌 구성원에게 보낸다 (`policy/notification.md` NOTI-4 잔소리)
- R-NOTI-5: 한 구성원이 한 가족에서 잔소리를 받는 간격에는 제한이 있다 (`policy/notification.md` NOTI-16 잔소리 횟수 제한)
- R-NOTI-6: 직접 쓴 잔소리 문구는 문구의 규칙을 지킨다 (`policy/notification.md` NOTI-17 잔소리 문구)

### 알림을 받는 기기 (`PushTarget`, 루트: 알림을 받는 기기)
속성과 행위는 정하지 않았다.

#### 규칙
- R-NOTI-3: 직접 로그아웃한 기기에는 알림을 보내지 않는다 (`policy/notification.md` NOTI-8 로그인 상태와 알림)

## 규칙
- R-NOTI-1: 먹임, 늦은 기록, 건너뛰기, 취소의 알림은 그 일을 한 본인에게 가지 않는다 (`policy/notification.md` NOTI-1 완료 알림, NOTI-3 늦은 기록 알림, NOTI-11 취소 알림, NOTI-12 건너뛰기 알림)
- R-NOTI-2: 먹였거나 건너뛴 복용의 미복용 알림은 보내지 않는다 (`policy/notification.md` NOTI-2 미복용 알림)
- R-NOTI-7: 미복용 알림은 가족과 시각이 같은 것끼리만 묶는다 (`policy/notification.md` NOTI-13 미복용 알림 묶기)
- R-NOTI-8: 새 구성원 알림은 가족장에게만 간다 (`policy/notification.md` NOTI-5 새 구성원 알림)
