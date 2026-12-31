# ADR-0026: notification이 medication, family, member를 참조하기

- 상태: 승인

## 상황
완료 알림은 먹였다고 기록한 본인을 뺀 구성원에게 간다(`policy/notification.md` NOTI-1 완료 알림). 알림에는 가족 이름, 기록한 구성원의 닉네임, 반려동물 이름, 약 이름이 들어간다. 먹임은 `medication`에서 일어난다. `notification`과 `medication`, `family`, `member` 사이의 방향은 정해지지 않았다.

## 결정
`notification`은 `medication`, `family`, `member`를 참조한다. `medication`과 `family`는 `notification`을 참조하지 않는다. 먹임은 `medication`이 이벤트로 알린다.

## 이유
- 복용의 기록은 알림이 없어도 성립한다.
- 알림의 종류가 늘어도 `medication`은 바뀌지 않는다. 받는 사람과 문구를 정하는 곳이 `notification` 하나다.

대신 받아들이는 것은 이렇다.
- `medication`의 코드만 읽어서는 먹임을 기록할 때 알림이 가는 것이 드러나지 않는다.
- `notification`이 다른 도메인의 조회에 기댄다. 그 조회가 바뀌면 `notification`도 바뀐다.

## 버린 대안
- `medication`이 `notification`을 직접 부르기: 호출이 코드에 보인다. 잔소리와 미복용 알림은 `notification`이 복용을 읽어야 해서 순환이 생긴다.
- 이벤트에 닉네임, 이름, 받는 사람을 모두 담기: `notification`이 다른 도메인을 읽지 않는다. 알림의 문구를 바꿀 때 `medication`도 바뀐다.
