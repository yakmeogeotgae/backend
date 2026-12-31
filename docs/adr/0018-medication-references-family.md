# ADR-0018: medication이 family를 참조하고 family는 medication을 참조하지 않기

- 상태: 승인

## 상황
약을 등록하려면 요청한 회원이 그 가족의 구성원인지 확인해야 한다. 약 삭제는 가족장인지도 확인해야 한다(`policy/prescription.md` RX-18 약과 처방의 관리 권한). 도메인 사이는 한 방향으로만 참조하고 순환은 구조 검사가 막는다(ADR-0003). `medication`과 `family` 사이의 방향은 정해지지 않았다.

## 결정
`medication`은 `family`를 참조한다. `family`는 `medication`을 참조하지 않는다.

## 이유
- 약의 API와 흐름이 `medication`에 놓인다. 구성원과 가족장의 확인은 `family`의 조회를 그대로 쓴다. `pet`과 같은 방향이다(ADR-0016).
- 가족을 삭제하면 `medication`의 요청이 가족의 확인에서 거절된다.

대신 받아들이는 것은 이렇다.
- `family`는 `medication`을 부르지 못한다. 가족의 일이 약을 바꿔야 하면 이벤트로 알린다(ADR-0021).

## 버린 대안
- `family`가 `medication`을 참조하기: 약의 API가 구성원 확인을 위해 `family`에 놓이거나, `medication`이 구성원을 확인할 방법이 없다.
- 참조 없이 `medication`의 쿼리가 `family`의 테이블을 조인하기: ADR-0014의 버린 대안과 같다. 구조 검사가 보지 못하는 의존이 생긴다.

## 변경
- 2026-12-22, #284: 가족을 삭제하면 `family`가 이벤트로 알리고 `medication`이 약을 지운다(ADR-0008, ADR-0021).
