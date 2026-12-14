# Plan: 반려동물을 별로 보낼 때 남은 복용 삭제

- 상태: 승인
- spec: `docs/spec/171-pet-star-dose-delete.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 아직 먹이지 않은 복용의 삭제 (`DoseManager`) | AC-1, AC-2, AC-3 |
| 2 | 별로 보내기 이벤트에서 삭제 (`PrescriptionManager.endAllOfPet`) | AC-1, AC-4, AC-5 |
| 3 | `PetService.sendPetToStar`의 NOTE에서 복용 삭제를 지우고 알림(#8)만 남긴다 | |

## 구조
새 클래스는 없다. 서비스와 표현 계층의 흐름, `PetManager.sendToStar`의 트랜잭션과 `PetSentToStar` 이벤트는 그대로다.

1. `PrescriptionManager.endAllOfPet(PetSentToStar)`: 그 반려동물의 진행 중인 처방을 종료하고(지금과 같다), 종료한 처방을 포함한 삭제되지 않은 처방의 id를 `DoseManager.deletePending(prescriptionIds, sentToStarAt)`에 넘긴다.
2. `DoseManager.deletePending`: 예정 시각이 `sentToStarAt`의 전날 0시부터 다음 날 0시 전까지인 복용을 읽는다(지금의 `DoseRepository.findScheduledBetween`). 그중 삭제되지 않은 기록이 없고 `Dose.progressStatusAt(sentToStarAt, null)`이 `PENDING`인 복용을 `sentToStarAt`에 삭제한다.

놓침의 판단은 `Dose`가 갖는다. 쿼리에 1시간의 기준을 두지 않는다.
