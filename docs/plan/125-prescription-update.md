# Plan: 처방 수정

- 상태: 승인
- spec: `docs/spec/125-prescription-update.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 반복 일정의 기준일 `RepeatRule.intervalStartDate`와 마이그레이션 `V202612132012` | R-MED-21: 며칠마다는 기준일을 가지고 다른 방식은 버린다(AC-7), 며칠마다의 기준일이 없으면 `nextDoseDate`로 거절한다(AC-5) |
| 2 | 처방 걸기의 기준일 (`PrescriptionManager.prescribe`) | AC-16(며칠마다의 기준일은 시작일이다) |
| 3 | 처방 수정 (`Prescription.update`) | AC-1(반복 일정과 끝나는 날이 바뀌고 반려동물, 약, 시작일은 그대로다), AC-11(끝나는 날 없음). R-MED-5: AC-8(빈 복용 시각, 같은 시각). R-MED-22: AC-9(어제, 오늘, 내일). R-MED-20: AC-10(시작일의 전날, 같은 날). R-MED-23: AC-5(어제, 오늘, 내일) |
| 4 | 반려동물의 처방 찾기 `PrescriptionReader.findOfPet` (구현·인프라 계층) | AC-14(그 반려동물의 처방을 찾는다, 없는 처방, 다른 반려동물의 처방) |
| 5 | 처방 수정 `PrescriptionManager.update` (구현·인프라 계층) | AC-2(DB에 남은 복용 시각은 보낸 것만 있고 이른 시각부터 돌려준다), AC-3(뺀 시각을 다시 넣는다), AC-4(DB에 남은 기준일), AC-6, AC-7(DB에 남은 반복 일정), AC-11(DB에서 끝나는 날이 없어진다), 실패하면 처방과 복용 시각이 바뀌지 않는다(AC-9) |
| 6 | 처방 수정 (응용 계층) | AC-1(가족장과 가족장이 아닌 구성원), AC-12(구성원이 아닌 회원), AC-13(별로 보낸 반려동물), AC-14(다른 반려동물의 처방). 셋은 확인 단계마다 걸려 있는 것 하나다 |
| 7 | 처방 수정 API (medication의 표현 계층)와 처방 걸기 응답의 `intervalStartDate` | AC-1(경로, 상태, 값의 전달, 응답의 모양), AC-4(응답의 `intervalStartDate`), AC-7(응답에 그 방식이 쓰는 값만 있다), AC-11(`endDate`를 빼거나 `null`로 보내면 응답에 없다), AC-15(`repeatType`과 `weekdays`의 정하지 않은 값. 없음과 `null`은 Validation 애너테이션만으로 거절해 확인하지 않는다), AC-16(처방 걸기 응답의 `intervalStartDate`) |
| 8 | E2E | `FamilyJourneyE2ETest`의 첫 여정에 건 처방을 고치는 단계를 더한다 (AC-1) |

AC-8의 반복 일정과 양의 값은 `RepeatRule`과 `DoseTime`의 기존 테스트(123)가 확인한다. 3은 `Prescription.update`가 같은 검사를 거치는지만 본다. AC-12의 없는 가족과 삭제된 가족은 `FamilyReader.findAsMember`가, AC-13의 없는 반려동물, 삭제된 반려동물, 다른 가족의 반려동물은 `PetReader.findInFamily`가 이미 확인한다. 6은 확인 단계가 걸려 있는지만 본다.

## 구조
- `PUT /v1/families/{familyId}/pets/{petId}/prescriptions/{prescriptionId}`: `PrescriptionController.updatePrescription` → `PrescriptionService.updatePrescription` → `FamilyReader.findAsMember` → `PetReader.findInFamily` → `PrescriptionManager.update` → `PrescriptionReader.findDoseTimes`. 컨트롤러는 인증한 회원의 ID를 `@AuthMember`로 받는다.
- `PrescriptionService.updatePrescription`은 처방 걸기와 같이 `PrescriptionWithDoseTimes`를 돌려준다. 의존은 `FamilyReader`, `PetReader`, `MedicineReader`, `PrescriptionManager`, `PrescriptionReader` 그대로다.
- `PrescriptionReader.findOfPet(petId, prescriptionId)`는 그 반려동물의 삭제되지 않은 처방을 찾고, 없으면 `DEFAULT_NOT_FOUND`로 거절한다.
- `PrescriptionManager.update(petId, updatePrescription)`는 `PrescriptionReader.findActive`로 진행 중인 처방을 찾고(AC-17), `RepeatRule`(며칠마다의 기준일은 `nextDoseDate`)과 `DoseTime`을 만들고, 오늘의 날짜를 읽어 `Prescription.update`를 부른다. 그 뒤 처방의 삭제되지 않은 `PrescriptionDoseTime`을 모두 삭제 상태로 바꾸고 새 `DoseTime`으로 `PrescriptionDoseTime`을 만들어 저장한다. 바꾸는 일이 둘이라 `@Transactional`을 선언한다. `PetManager.update`가 `PetReader`로 찾는 것과 같은 방식이다.
- `PrescriptionManager.prescribe`는 며칠마다의 기준일로 시작일을 넣어 `RepeatRule`을 만든다.
- 처방 애그리거트: `Prescription.update(repeatRule, doseTimes, endDate, today)`는 복용 시각이 비었는지, 같은 시각이 있는지, 끝나는 날이 오늘이나 시작일보다 앞인지, 며칠마다의 기준일이 오늘보다 뒤인지 검사를 모두 마친 뒤 반복 일정과 끝나는 날을 바꾼다. 복용 시각은 `prescribe`처럼 검사만 하고 갖지 않는다. 복용 시각의 검사는 `prescribe`와 함께 쓴다.
- `RepeatRule`은 기준일 `intervalStartDate`를 `prescription.interval_start_date`에 둔다. 며칠마다이면 기준일이 없을 때 `nextDoseDate`로 거절하고, 다른 방식이면 버린다.
- `PrescriptionDoseTime`의 `@Table` 유일 제약을 지운다. 유일은 마이그레이션의 부분 유일 인덱스가 지킨다.
- 입력 DTO는 `UpdatePrescription`(`medication.input`) 하나다. 처방의 ID(경로), 반복 방식과 그 값, 다음에 먹일 날, 복용 시각(시각과 양의 목록), 끝나는 날을 담는다. 반려동물의 ID는 상위 자원의 식별자라 담지 않는다. 값이 3개 이상이라 서비스는 그대로 넘긴다.
- 요청 DTO는 `PrescriptionUpdateRequest`다. 필수 여부와 타입만 검사한다. `nextDoseDate`의 며칠마다일 때의 필수 여부는 `RepeatRule`이 검사한다.
- 응답 DTO는 `PrescriptionResponse`를 그대로 쓰고 `intervalStartDate`를 더한다.
