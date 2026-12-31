# Plan: 처방을 종료할 때 남은 복용 삭제

- 상태: 승인
- spec: `docs/spec/170-prescription-end-dose-delete.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 처방의 남은 복용 삭제 (`DoseManager`) | `DoseManagerTest`: AC-1, AC-2, AC-3(먹임, 건너뛰기), AC-4, R-MED-28 |
| 2 | 처방을 종료할 때 1을 부른다 (`PrescriptionManager.end`) | `PrescriptionManagerTest`: AC-1 |
| 3 | API 문서의 처방 종료 설명에 남은 복용의 삭제를 더한다 (`PrescriptionControllerDocs`) | 없음 |

## 구조
- 서비스는 바꾸지 않는다. `PrescriptionService.endPrescription`은 지금처럼 `prescriptionManager.end`를 부른다
- `PrescriptionManager.end()` (`@Transactional`): 진행 중인 처방 찾기 → 지금 시각 읽기 → `prescription.end(now)` → `doseManager`에 처방의 id와 `now`를 넘겨 남은 복용 삭제
- `DoseManager`: 예정 시각이 받은 시각보다 뒤이고 기록이 없는 복용을 삭제하는 메서드 하나 (`@Transactional`)
- 자동 종료(`endAllPastEndDate`)와 별로 보낼 때의 종료(`endAllOfPet`)는 바꾸지 않는다
- 입력 DTO, 응답 DTO, 마이그레이션은 없다
