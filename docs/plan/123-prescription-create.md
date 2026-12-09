# Plan: 처방 걸기

- 상태: 승인
- spec: `docs/spec/123-prescription-create.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 반복 일정 값 객체 `RepeatRule` (medication의 도메인 계층) | R-MED-21: AC-2(방식마다 그 방식의 값을 가진다. 쓰지 않는 값은 버린다), AC-3(요일 없음과 빈 목록, 날수 없음과 1과 2, 날짜 없음과 0과 1과 31과 32) |
| 2 | 복용 시각 값 객체 `DoseTime` | R-MED-4: AC-6(0, 0.1, 0.5, 0.25, 999.9, 1000.0) |
| 3 | 처방 걸기 (`Prescription.prescribe`), 처방의 복용 시각 엔티티 `PrescriptionDoseTime`, 마이그레이션 `V202612081917` | AC-1(반려동물, 약, 반복 일정, 시작일, 끝나는 날을 가진다), AC-8(끝나는 날 없음), AC-15(빈 복용 시각). R-MED-5: AC-5. R-MED-19: AC-7(어제, 오늘, 내일). R-MED-20: AC-9(시작일의 전날, 같은 날) |
| 4 | 약 찾기 `MedicineReader.findInFamily` (구현·인프라 계층) | AC-14(가족의 약을 찾는다, 없는 약, 다른 가족의 약) |
| 5 | 처방 걸기 `PrescriptionManager.prescribe`와 복용 시각 찾기 `PrescriptionReader.findDoseTimes` (구현·인프라 계층) | AC-1(DB에 남은 값. 요일과 복용 시각을 포함한다), AC-4(이른 시각부터 돌려준다). R-MED-6: AC-10, AC-11 |
| 6 | 처방 걸기 (응용 계층) | AC-1(가족장과 가족장이 아닌 구성원), AC-12(구성원이 아닌 회원), AC-13(별로 보낸 반려동물), AC-14(다른 가족의 약). 셋은 확인 단계마다 걸려 있는 것 하나다 |
| 7 | 처방 API (medication의 표현 계층)와 오류 코드 `PRESCRIPTION_ALREADY_ACTIVE` | AC-1(경로, 상태, 값의 전달, 응답의 모양), AC-2(응답에 그 방식이 쓰는 값만 있다), AC-8(응답에 `endDate`가 없다), AC-10(409의 응답 모양), AC-15(`repeatType`과 `weekdays`의 정하지 않은 값. 없음과 `null`은 Validation 애너테이션만으로 거절해 확인하지 않는다) |
| 8 | E2E | `FamilyJourneyE2ETest`의 첫 여정에 약을 등록한 뒤 반려동물에게 거는 단계를 더한다 (AC-1) |

AC-12의 없는 가족과 삭제된 가족은 `FamilyReader.findAsMember`가, AC-13의 없는 반려동물, 삭제된 반려동물, 다른 가족의 반려동물은 `PetReader.findInFamily`가 이미 확인한다. 6은 확인 단계가 걸려 있는지만 본다.

## 구조
- `POST /v1/families/{familyId}/pets/{petId}/prescriptions`: `PrescriptionController.prescribe` → `PrescriptionService.prescribe` → `FamilyReader.findAsMember` → `PetReader.findInFamily` → `MedicineReader.findInFamily` → `PrescriptionManager.prescribe` → `PrescriptionReader.findDoseTimes`. 컨트롤러는 인증한 회원의 ID를 `@AuthMember`로 받는다.
- `PrescriptionService`는 `FamilyReader`(구성원 확인, ADR-0018), `PetReader`(반려동물 확인, ADR-0019), `MedicineReader`(약 확인), `PrescriptionManager`(걸기), `PrescriptionReader`(복용 시각 찾기)에 의존한다. 서비스는 응용 계층의 DTO `PrescriptionWithDoseTimes`(처방과 복용 시각의 목록)를 돌려준다. `Prescription`이 복용 시각을 갖지 않아 엔티티 하나로 표현하지 못한다.
- `MedicineReader.findInFamily(familyId, medicineId)`는 그 가족의 삭제되지 않은 약을 찾고, 없으면 `DEFAULT_NOT_FOUND`로 거절한다.
- `PrescriptionManager.prescribe(petId, medicineId, newPrescription)`는 `RepeatRule`과 `DoseTime`을 만들고, 오늘의 날짜를 읽는다. 같은 반려동물에게 같은 약의 처방이 있으면 `PRESCRIPTION_ALREADY_ACTIVE`로 거절한 뒤, `Prescription.prescribe`를 불러 처방을 저장하고, 처방의 ID와 `DoseTime`으로 `PrescriptionDoseTime`을 만들어 저장한다. 저장이 둘이라 `@Transactional`을 선언한다.
- `PrescriptionReader.findDoseTimes(prescriptionId)`는 그 처방의 `DoseTime`을 이른 시각부터 돌려준다.
- 처방 애그리거트: `Prescription`이 반려동물의 ID, 약의 ID, `RepeatRule`, 시작일, 끝나는 날을 가진다. `Prescription.prescribe`는 `DoseTime`의 목록을 받아 검사만 하고 갖지 않는다. 복용 시각이 비었는지, 같은 시각이 있는지, 시작일이 오늘보다 앞인지, 끝나는 날이 시작일보다 앞인지는 `Prescription`이 검사한다. 오늘은 인자로 받는다. 반려동물, 약과 JPA 연관관계를 두지 않는다.
- `RepeatRule`은 `@Embeddable`이다. 요일은 `prescription.weekdays`의 한 컬럼에 둔다.
- `PrescriptionDoseTime`은 처방의 ID와 `DoseTime`(`@Embedded`)을 가진 엔티티이고 `prescription_dose_time`에 둔다. `Prescription`과 JPA 연관관계를 두지 않고 ID로 잇는다. `Family`와 `FamilyMember`(ADR-0012)와 같은 방식이다.
- 입력 DTO는 `NewPrescription`(`medication.input`) 하나다. 약의 ID, 반복 방식과 그 값, 복용 시각(시각과 양의 목록), 시작일, 끝나는 날을 담는다. 반려동물의 ID는 상위 자원의 식별자라 담지 않는다. 값이 3개 이상이라 서비스는 그대로 넘긴다.
- 요청 DTO는 `PrescriptionCreateRequest`다. 필수 여부와 타입만 검사한다. `time`은 `HH:mm` 형식으로 받는다.
- 응답 DTO는 `PrescriptionResponse`(id, 반려동물의 id, 약의 id, 반복 방식과 그 값, 복용 시각, 시작일, 끝나는 날)와 중첩 record인 복용 시각의 응답이다. `PrescriptionWithDoseTimes`에서 만든다.
