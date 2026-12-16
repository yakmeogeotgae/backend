# Spec: 잔소리 보내기

- 상태: 승인
- 관련: `docs/domain/notification.md` R-NOTI-3, R-NOTI-4, R-NOTI-5, R-NOTI-6, R-NOTI-14, `docs/domain/medication.md` R-MED-13, ADR-0020, ADR-0026, ADR-0027, `docs/spec/194-completion-notification.md`, `docs/spec/195-missed-dose-notification.md`, `policy/notification.md` NOTI-4 잔소리, NOTI-15 알림을 받는 기기, NOTI-16 잔소리 횟수 제한, NOTI-17 잔소리 문구, NOTI-18 받은 잔소리, `policy/dose.md` DOSE-4 중복 기록 안내, DOSE-8 취소 뒤의 상태, `policy/pet.md` PET-6 별로 보내기

## 목표
구성원이 아직 처리하지 않은 복용을 다른 구성원에게 재촉할 수 있게 한다.

## 범위
- 할 것:
  - 복용, 받는 사람, 준비된 문구를 골라 잔소리를 보내는 API
  - 보낼 수 있는 복용과 시간, 받는 사람의 확인
  - 한 가족에서 한 사람이 받는 간격의 제한. 겹친 요청에서도 지킨다
  - 받는 사람의 모든 기기로 푸시를 보내기
- 안 할 것:
  - 대기 중인 구성원을 보내기 전에 보여 주는 API (#197)
  - 문구를 직접 쓰기와 일부에게만 보내기 (2차. NOTI-16, NOTI-17)
  - 보내지 못한 푸시를 나중에 다시 보내기 (ADR-0027). 푸시가 가지 않았어도 잔소리는 보낸 것이고, 받는 사람은 대기 중이 된다
  - 등록한 기기가 하나도 없는 구성원을 고른 경우의 처리. 요청은 성공하고 대기 중이 되지만, 그 구성원은 푸시를 받지 못한다
  - 잔소리를 보내는 동안 다른 구성원이 그 복용을 기록하거나 처방을 종료한 경우의 처리. 푸시가 그대로 간다
  - 잔소리를 보내는 동안 받는 사람이 가족에서 나간 경우의 처리. 푸시가 그대로 간다
  - 가족에서 나간 회원이 10분 안에 다시 참여한 경우의 처리. 앞에서 받은 잔소리의 대기가 이어진다
  - 오래된 잔소리를 지우기. 행이 계속 쌓인다
  - 대기 중인지 찾는 조회의 인덱스. 느린지 측정하지 않았다
- 먼저 필요: 완료 알림의 발송 (#194)

## 수용 기준
따로 적지 않으면 가족에는 누나, 엄마, 아빠가 있고 모두 기기를 하나씩 등록했다. 복용은 콩이의 오전 8시 복용이고, 기록이 없고, 처방은 진행 중이다. 지금은 8시 5분이고, 잔소리를 받은 사람은 없다. 문구, 오류 코드, 푸시의 모양은 `API`에 있다.

### 보내기
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 누나가 엄마와 아빠를 골라 보낸다 (NOTI-4) | 201. 엄마와 아빠의 기기로 잔소리가 하나씩 가고, 누나에게는 가지 않는다 |
| AC-2 | 누나가 아빠만 골라 보낸다 | 아빠에게만 간다 |
| AC-3 | 준비된 문구 세 가지를 하나씩 골라 보낸다. 문구마다 확인한다 (NOTI-17) | 고른 문구가 푸시의 본문이다 |
| AC-4 | 아빠가 두 기기에 로그인했다 (NOTI-15) | 아빠의 두 기기에 모두 간다 |
| AC-5 | FCM이 오류로 답하거나 응답하지 않는다 (ADR-0027) | 201. 잔소리는 저장되고, 요청은 FCM의 응답을 기다리지 않는다 |

### 보낼 수 있는 시간
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-6 | 지금이 7시 59분 59초다 (NOTI-4) | 409 `NUDGE_NOT_OPEN` |
| AC-7 | 지금이 8시 0분 0초 / 놓침이 된 뒤인 23시 59분 59초다. 조건마다 확인한다 (NOTI-4) | 잔소리가 간다 |
| AC-8 | 지금이 다음 날 0시 0분 0초다 (NOTI-4) | 409 `NUDGE_CLOSED` |

### 보낼 수 있는 복용
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-9 | 복용에 먹임 / 건너뛰기 기록이 있다. 조건마다 확인한다 (NOTI-4) | 409 `DOSE_ALREADY_RECORDED`. `error.data`가 먼저 남긴 기록이다 |
| AC-10 | 먹임을 기록했다가 취소했다 (DOSE-8) | 잔소리가 간다 |
| AC-11 | 8시의 복용에 기록이 없는 채로 8시 3분에 처방을 종료했다 (R-NOTI-14) | 409 `NUDGE_PRESCRIPTION_ENDED` |
| AC-12 | 놓침이 된 뒤 콩이를 별로 보냈다 (PET-6) / 복용이 없거나 삭제됐다 / 다른 가족의 복용이다. 조건마다 확인한다 | 404 `DEFAULT_NOT_FOUND` |

### 받는 사람
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-13 | 받는 사람에 보내는 사람 자신이 있다 (NOTI-4) | 400 `DEFAULT_VALIDATION_FAILED`, 필드 `receiverIds`. 아무에게도 가지 않는다 |
| AC-14 | 받는 사람에 구성원이 아닌 회원이 있다 | 404 `DEFAULT_NOT_FOUND`. 아무에게도 가지 않는다 |
| AC-15 | 받는 사람이 없거나 비었다 / 문구가 없다 / 정하지 않은 문구다. 조건마다 확인한다 | 400 `DEFAULT_VALIDATION_FAILED`와 그 필드 |
| AC-16 | 구성원이 아닌 회원이 보낸다 | 404 `DEFAULT_NOT_FOUND` |
| AC-23 | 받는 사람의 첫 항목이 `null`이다 | 400 `DEFAULT_VALIDATION_FAILED`, 필드 `receiverIds[0]` |

### 받는 간격
| 번호 | 상황 | 결과 |
|---|---|---|
| AC-17 | 누나가 8시 5분 0초에 아빠에게 보냈다. 엄마가 8시 14분 59초에 아빠에게 보낸다 (NOTI-16) | 429 `NUDGE_RECEIVER_WAITING`. `error.data`에 아빠와, 다시 보낼 수 있는 시각 8시 15분 0초가 있다 |
| AC-18 | AC-17에서 엄마가 8시 15분 0초에 보낸다 (NOTI-16) | 잔소리가 간다 |
| AC-19 | 누나가 8시 복용으로 아빠에게 보낸 뒤, 10분이 지나기 전에 같은 가족의 다른 복용으로 아빠에게 보낸다 (NOTI-16) | 429 `NUDGE_RECEIVER_WAITING` |
| AC-20 | 아빠만 대기 중인데 아빠와 엄마를 함께 고른다 (NOTI-16) | 429 `NUDGE_RECEIVER_WAITING`. `error.data`에 아빠만 있다. 아무에게도 가지 않고, 엄마는 대기 중이 되지 않는다 |
| AC-21 | 아빠가 다른 가족에서 5분 전에 잔소리를 받았다 (NOTI-16) | 이 가족에서 보낸 잔소리가 간다 |
| AC-22 | 누나와 엄마가 동시에 아빠에게 보낸다 (R-NOTI-5) | 하나만 201이고 다른 하나는 429 `NUDGE_RECEIVER_WAITING`이다. 아빠에게 하나만 간다 |

## API
### `POST /v1/families/{familyId}/doses/{doseId}/nudges`
로그인이 필요하다. 구성원이면 누구나 보낸다.

요청:
```json
{
  "receiverIds": [5, 6],
  "phrase": "TAKE_CARE"
}
```

- `receiverIds`: 받는 구성원의 회원 id. 필수이고 하나 이상이다. 같은 id가 여러 번 있으면 한 번으로 본다
- `phrase`: 준비된 문구. 필수다

| `phrase` | 문구 |
|---|---|
| `TIME_TO_GIVE` | `약 먹일 시간이에요` |
| `TAKE_CARE` | `{반려동물 이름} 약 챙겨 주세요` |
| `RECORD_IF_GIVEN` | `먹였으면 기록해 주세요` |

응답은 201이고 `data`는 `null`이다.

오류는 이렇다. 여럿에 해당하면 표의 위에 있는 오류로 응답한다.

| 코드 | 상태 | 상황 |
|---|---|---|
| `DEFAULT_VALIDATION_FAILED` | 400 | `receiverIds`나 `phrase`가 없거나 비었다. `receiverIds`에 `null`인 항목이 있다. `phrase`가 정하지 않은 값이다 |
| `DEFAULT_NOT_FOUND` | 404 | 보내는 회원이 구성원이 아니다. 이 가족에 그 복용이 없다. 별로 보낸 반려동물의 복용이다 |
| `DOSE_ALREADY_RECORDED` | 409 | 이미 먹였거나 건너뛰었다. `error.data`는 중복 기록의 오류 응답과 같다(`docs/spec/164-dose-give.md`) |
| `NUDGE_PRESCRIPTION_ENDED` | 409 | 처방을 종료했다 |
| `NUDGE_NOT_OPEN` | 409 | 예정 시각 전이다 |
| `NUDGE_CLOSED` | 409 | 예정한 날이 지났다 |
| `DEFAULT_VALIDATION_FAILED` | 400 | `receiverIds`에 보내는 회원이 있다 |
| `DEFAULT_NOT_FOUND` | 404 | `receiverIds`에 구성원이 아닌 회원이 있다 |
| `NUDGE_RECEIVER_WAITING` | 429 | 받는 사람 중 대기 중인 구성원이 있다 |

`NUDGE_RECEIVER_WAITING`의 `error.data`는 고른 사람 중 대기 중인 구성원의 목록이다.

```json
{
  "result": "ERROR",
  "error": {
    "status": 429,
    "code": "NUDGE_RECEIVER_WAITING",
    "message": "잔소리를 받은 지 10분이 지나지 않은 구성원이 있습니다.",
    "data": [
      {
        "memberId": 5,
        "nickname": "아빠",
        "availableAt": "2026-12-17T08:15:00"
      }
    ]
  }
}
```

- `availableAt`: 다시 보낼 수 있는 시각. 잔소리를 받은 시각에서 10분 뒤다(NOTI-16)

### 잔소리 푸시
앱이 FCM에서 받는 푸시다. 누나가 `우리 가족`의 콩이의 오전 8시 복용으로 보낸 예다.

```json
{
  "notification": {
    "title": "우리 가족 · 누나",
    "body": "콩이 약 챙겨 주세요"
  },
  "data": {
    "type": "NUDGE",
    "familyId": "3",
    "scheduledAt": "2026-12-17T08:00:00",
    "doseId": "41"
  }
}
```

- `title`: `{가족 이름} · {보낸 사람의 닉네임}`
- `body`: 고른 문구
- `scheduledAt`: 복용의 예정 시각
- `doseId`: 앱이 여는 복용의 id (NOTI-18)
- 이름은 모두 보낼 때의 값이고, 데이터의 값은 모두 문자열이다

## 데이터 변경
마이그레이션 버전은 `V202612161423`이다. `nudge`에는 행이 없어 `NOT NULL`인 열을 기본값 없이 더한다.

`nudge`에 더하는 열:

| 열 | 타입 | 제약 |
|---|---|---|
| `family_id` | BIGINT | NOT NULL, `family`의 FK |
| `dose_id` | BIGINT | NOT NULL, `dose`의 FK |
| `sender_id` | BIGINT | NOT NULL, `member`의 FK |
| `phrase` | VARCHAR(30) | NOT NULL |
| `sent_at` | TIMESTAMP(6) | NOT NULL |

새 테이블 `nudge_receiver`. 공통 열(`id`, `created_at`, `updated_at`, `status`, `deleted_at`)은 다른 테이블과 같다.

| 열 | 타입 | 제약 |
|---|---|---|
| `nudge_id` | BIGINT | NOT NULL, `nudge`의 FK |
| `member_id` | BIGINT | NOT NULL, `member`의 FK |

`nudge_receiver`의 `(nudge_id, member_id)`는 유일하다.
