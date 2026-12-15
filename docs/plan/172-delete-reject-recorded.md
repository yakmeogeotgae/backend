# Plan: 기록이 있는 처방과 반려동물의 삭제 거절

- 상태: 승인
- spec: `docs/spec/172-delete-reject-recorded.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 처방들에 기록이 있는지 확인 (`DoseReader`, `DoseRecordRepository`) | `DoseReaderTest`: 먹임, 건너뛰기, 취소한 기록, 기록 없음, 다른 처방의 기록 |
| 2 | 기록이 있는 처방의 삭제 거절 (`Prescription.delete`, `PRESCRIPTION_HAS_RECORDS`) | `PrescriptionTest`: R-MED-10 |
| 3 | 처방 삭제에서 1과 2를 부른다 (`PrescriptionManager.delete`) | `PrescriptionManagerTest`: AC-1(먹임, 건너뛰기), AC-2, AC-3, AC-4, R-MED-10 |
| 4 | 반려동물 삭제 이벤트에서 기록이 있으면 거절 (`PrescriptionManager.deleteAllOfPet`, `PET_HAS_RECORDS`) | `PrescriptionManagerTest`: AC-5(먹임, 건너뛰기), AC-6, AC-7, AC-8, AC-9, R-PET-5 |
| 5 | API 문서의 처방 삭제와 반려동물 삭제에 409를 더하고, 처방 삭제의 설명에 복용의 삭제를 더한다 (`PrescriptionControllerDocs`, `PetControllerDocs`) | 없음 |

## 구조
새 클래스는 없다. 서비스, 컨트롤러, `PetManager.delete`, `PetDeleted` 이벤트는 바꾸지 않는다. 입력 DTO와 응답 DTO의 변경은 없다.

- `DoseReader`: 처방 id의 목록을 받아 기록이 하나라도 있는지 알려 주는 메서드 하나. 삭제되지 않은 복용의 삭제되지 않은 기록을 쿼리 하나로 확인한다
- `Prescription.delete(recorded, now)`: 기록이 있으면 `PRESCRIPTION_HAS_RECORDS`로 거절하고, 없으면 삭제한다. `Medicine.delete(prescribed, now)`와 같은 모양이다
- `PrescriptionManager.delete()` (`@Transactional`): 처방 찾기 → `DoseReader`로 기록 확인 → `prescription.delete(recorded, now)` → 복용 시각과 복용 삭제
- `PrescriptionManager.deleteAllOfPet(PetDeleted)` (`@Transactional`): 그 반려동물의 종료한 처방을 포함한 처방 찾기 → `DoseReader`로 기록 확인 → 있으면 `PET_HAS_RECORDS`로 거절 → 처방, 복용 시각, 복용 삭제

`pet`은 `medication`을 참조하지 못해(ADR-0019) 반려동물의 거절을 이벤트를 받는 곳에서 한다. 반려동물의 삭제와 같은 트랜잭션이라(ADR-0021), 거절하면 반려동물의 삭제도 롤백된다.
