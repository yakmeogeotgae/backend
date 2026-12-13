# Plan: 처방 다시 활성화

- 상태: 승인
- spec: `docs/spec/127-prescription-reactivate.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 처방의 다시 활성화 (`Prescription.reactivate`) | AC-1(상태가 진행 중이고 종료한 시각이 없다. 원래 시작일이 앞이든 뒤든 시작일이 받은 날이다. 반복 방식의 값은 그대로다). R-MED-24: AC-2(끝나는 날이 어제), AC-3(오늘, 내일, 없음). AC-4(며칠마다의 기준일) |
| 2 | 종료한 처방 찾기 `PrescriptionReader.findEnded` | AC-9(그 반려동물의 종료한 처방을 찾는다, 없는 처방, 삭제한 처방, 다른 반려동물의 처방). AC-5(진행 중인 처방) |
| 3 | `PrescriptionManager.reactivate` | AC-1(DB에 남은 상태와 시작일, 복용 시각이 그대로다). R-MED-6: AC-6(같은 약의 진행 중인 처방이 있으면 거절하고 종료한 처방이 그대로다) |
| 4 | 처방 다시 활성화 (응용 계층) | AC-1(가족장이 아닌 구성원), AC-7(구성원이 아닌 회원), AC-8(별로 보낸 반려동물). 거절은 확인 단계마다 걸려 있는 것 하나다 |
| 5 | 처방 다시 활성화 API (medication의 표현 계층) | AC-1(경로, 상태 200, 값의 전달, `data`가 `null`) |

AC-7의 없는 가족과 삭제된 가족은 `FamilyReader.findAsMember`가, AC-8의 없는 반려동물, 삭제된 반려동물, 다른 가족의 반려동물은 `PetReader.findInFamily`가 이미 확인한다. 4는 확인 단계가 걸려 있는지만 본다. 다시 활성화는 핵심 흐름이 아니라 E2E 여정에 더하지 않는다.

## 구조
- `DELETE /v1/families/{familyId}/pets/{petId}/ended-prescriptions/{prescriptionId}`: `PrescriptionController.reactivatePrescription` → `PrescriptionService.reactivatePrescription` → `FamilyReader.findAsMember` → `PetReader.findInFamily` → `PrescriptionManager.reactivate`. 컨트롤러는 인증한 회원의 ID를 `@AuthMember`로 받는다.
- `PrescriptionService.reactivatePrescription(memberId, familyId, petId, prescriptionId)`는 값을 돌려주지 않는다. 저장이 `PrescriptionManager.reactivate` 하나라 서비스는 트랜잭션을 열지 않는다.
- `PrescriptionManager.reactivate(petId, prescriptionId)`는 `PrescriptionReader.findEnded`로 처방을 찾고, 같은 약의 진행 중인 처방이 있으면 거절한 뒤, 현재 날짜를 읽어 `Prescription.reactivate`를 부른다. 중복 검사는 `prescribe`의 것과 함께 쓴다. `@Transactional`을 선언해 변경 감지로 저장한다.
- `PrescriptionReader.findEnded(petId, prescriptionId)`는 그 반려동물의 삭제되지 않은 종료한 처방을 찾고, 없으면 `DEFAULT_NOT_FOUND`로 거절한다.
- 처방 애그리거트: `Prescription.reactivate(today)`는 상태를 진행 중으로 바꾸고, 종료한 시각을 비우고, 시작일을 받은 날로 하고, 받은 날보다 앞인 끝나는 날을 비우고, 기준일이 받은 날인 반복 일정으로 바꾼다. 새 반복 일정은 값 객체 `RepeatRule`이 만든다. 종료한 처방인지는 `findEnded`가 거르므로 다시 검사하지 않는다.
- 입력 DTO, 요청 DTO, 응답 DTO는 없다. 경로의 ID를 컨트롤러가 그대로 넘긴다. `ApiResponse`의 `data`는 `null`이다.
