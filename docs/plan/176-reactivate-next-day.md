# Plan: 처방 다시 활성화의 시작일을 다음 날로 변경

- 상태: 승인
- spec: `docs/spec/176-reactivate-next-day.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 다시 활성화의 새 시작일과 기준일을 다음 날로, 끝나는 날을 비우는 기준을 새 시작일로 바꾼다 (`Prescription.reactivate`) | 도메인 테스트 `PrescriptionTest`: AC-1, AC-2(오늘), AC-3(없음, 내일, 모레), AC-4. 지금의 127:AC-1~4 테스트의 기대값을 바꾼다 |
| 2 | 다시 활성화에서 오늘 복용 만들기를 뺀다 (`PrescriptionManager.reactivate`) | `PrescriptionManagerTest`: AC-5. 162:AC-2 테스트를 바꾼다. 127:AC-1 테스트의 시작일 기대값을 다음 날로 바꾼다 |
| 3 | 오늘 복용이 이미 있는 처방의 테스트(162:AC-4)를 지운다 (`DoseManagerTest`) | 없음. 처방을 걸 때는 오늘의 복용이 아직 없다. 0시 생성이 있는 복용을 빼는 것은 161의 테스트가 확인한다 |
| 4 | API 문서의 다시 활성화 설명을 바꾼다 (`PrescriptionControllerDocs`) | AC-6 |

## 구조
- 서비스는 바꾸지 않는다. `PrescriptionService`는 지금처럼 `prescriptionManager.reactivate`를 부른다
- `Prescription.reactivate(today)`: 받는 값은 지금처럼 오늘이다. 새 시작일(`today`의 다음 날)은 처방이 계산한다
- `PrescriptionManager.reactivate()`: `doseManager.scheduleRestOfToday` 호출을 지운다. 트랜잭션은 지금과 같다
- `DoseManager.scheduleRestOfToday()`: 처방을 걸 때만 부른다. 설명의 "다시 활성화" 부분을 지운다
- 마이그레이션, 입력 DTO, 응답 DTO는 없다
