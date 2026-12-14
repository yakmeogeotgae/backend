# Plan: 처방을 걸거나 다시 활성화할 때 복용 생성

- 상태: 승인
- spec: `docs/spec/162-dose-on-prescribe.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 복용이 어느 시각 뒤인지의 판단 (`Dose`) | 도메인 테스트 `DoseTest`: AC-1의 직전, 같은 시각, 직후 |
| 2 | 건 시각 뒤의 오늘 복용을 만드는 구현 계층 메서드 (`DoseManager`) | `DoseManagerTest`: AC-1, AC-3, AC-4 |
| 3 | 처방 걸기와 다시 활성화에서 부른다 (`PrescriptionManager`) | `PrescriptionManagerTest`: AC-1(걸기), AC-2 |

## 구조
- 서비스는 바꾸지 않는다. `PrescriptionService`는 지금처럼 `prescriptionManager.prescribe`, `reactivate`를 부른다
- `PrescriptionManager.prescribe()`, `reactivate()`(`medication/implement`): 지금의 `@Transactional` 안에서 마지막에 `doseManager.scheduleRestOfToday(prescription, now)`를 부른다. 처방과 복용이 함께 저장된다
  - 현재 시각은 한 번만 읽어, 처방에 넘기는 오늘과 `now`에 함께 쓴다
- `DoseManager.scheduleRestOfToday(prescription, now)`: `@Transactional`
  1. `now`의 날이 `prescription.isDoseDay`가 아니면 끝낸다
  2. 그 처방의 복용 시각과 오늘의 삭제하지 않은 복용을 찾는다
  3. 없는 것 가운데 `dose.isScheduledAfter(now)`인 것만 `Dose.schedule`로 만들어 저장한다
- 마이그레이션, 입력 DTO, 응답 DTO는 없다
