# Spec: 가족, 반려동물, 약, 복용 시각의 개수 상한

- 상태: 승인
- 관련: `docs/domain/family.md` R-FAMILY-13, `docs/domain/pet.md` R-PET-10, `docs/domain/medication.md` R-MED-5, R-MED-30, `docs/domain/notification.md` R-NOTI-15, `docs/spec/58-family-create-list.md`, `docs/spec/61-family-join.md`, `docs/spec/107-pet-register-list.md`, `docs/spec/109-pet-send-to-star.md`, `docs/spec/121-medicine-register.md`, `docs/spec/123-prescription-create.md`, `docs/spec/125-prescription-update.md`, `docs/spec/193-device-token-register.md`, `policy/pet.md` PET-1 반려동물 수, `policy/family.md` FAM-3 여러 가족, FAM-13 참여 확인, `policy/prescription.md` RX-2 약 목록의 소유, RX-11 반복 일정

## 목표
한 가족의 양이 끝없이 커져 0시의 복용 생성이 느려지지 않게, 기획이 정한 개수의 상한을 넘는 요청을 거절한다.

## 범위
- 할 것:
  - 반려동물 등록과 되돌리기에서 가족의 반려동물 수 확인
  - 가족 만들기와 초대 코드 참여에서 회원이 속한 가족 수 확인
  - 약 등록에서 가족의 약 수 확인
  - 처방 걸기와 수정에서 복용 시각 수 확인
  - 기기 토큰 등록에서 기기 토큰의 길이 확인
- 안 할 것:
  - 같은 가족이나 같은 회원의 요청 여럿이 동시에 오는 경우의 처리 (담당자 결정). 겹친 요청의 수만큼 상한을 넘는 경우가 있다(R-FAMILY-13, R-PET-10, R-MED-30). 예: 반려동물이 5마리인 가족에 등록 둘이 동시에 오면 7마리가 된다. 그 뒤의 등록은 거절한다
  - 거절할 이유가 둘 이상인 요청이 어느 오류로 응답하는지. 예: 가족 5개에 속한 회원이 차단된 가족에 참여한다
  - 초대 코드 확인(`POST /api/v1/invite-code-checks`)에서 미리 알려 주기. 가족 5개에 속한 회원에게도 지금처럼 가족을 알려 주고, 참여에서 거절한다
  - 이미 상한을 넘은 데이터의 정리. 있던 것은 그대로 두고 새 요청만 거절한다. 복용 시각이 11개 이상인 처방은 10개 이하로 줄여야 수정된다
- 먼저 필요: 없음

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를 따른다. 글자 수는 유니코드 코드 포인트로 센다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 반려동물이 6마리인 가족에 반려동물을 등록한다 (PET-1) | 409 `PET_LIMIT_REACHED`. 반려동물은 생기지 않는다. 5마리이면 등록한다. 별로 보낸 반려동물, 삭제한 반려동물, 다른 가족의 반려동물은 세지 않는다 |
| AC-2 | 반려동물이 6마리인 가족의 가족장이 별로 보낸 반려동물을 되돌린다 (PET-1) | 409 `PET_LIMIT_REACHED`. 반려동물은 별로 보낸 상태 그대로다. 5마리이면 되돌린다 |
| AC-3 | 가족 5개에 속한 회원이 가족을 만든다 (FAM-3) | 409 `FAMILY_LIMIT_REACHED`. 가족은 생기지 않는다. 4개이면 만든다. 만든 가족과 참여한 가족을 함께 센다. 내보내진 가족은 세지 않는다 |
| AC-4 | 가족 5개에 속한 회원이 초대 코드로 다른 가족에 참여한다 (FAM-3) | 409 `FAMILY_LIMIT_REACHED`. 구성원이 되지 않는다. 4개이면 참여한다 |
| AC-5 | 가족 5개에 속한 회원이 차단이 풀린 가족에 다시 참여한다 (FAM-3) | AC-4와 같다. 내보내짐 안내도 그대로 남는다 |
| AC-6 | 가족 5개에 속한 회원이 이미 구성원인 가족의 초대 코드로 참여한다 (FAM-13) | 201. 지금처럼 그 가족을 돌려주고 구성원은 늘지 않는다 |
| AC-7 | 약이 50개인 가족에 약을 등록한다 (RX-2) | 409 `MEDICINE_LIMIT_REACHED`. 약은 생기지 않는다. 49개이면 등록한다. 삭제한 약과 다른 가족의 약은 세지 않는다 |
| AC-8 | 복용 시각이 11개인 처방을 건다. 진행 중인 처방의 복용 시각을 11개로 수정한다. 조건마다 거절한다 (RX-11) | 400 `DEFAULT_VALIDATION_FAILED`. `field`는 `doseTimes`다. 처방은 생기거나 바뀌지 않는다. 10개는 받는다 |
| AC-9 | 501자인 기기 토큰을 등록한다 (담당자 결정) | 400 `DEFAULT_VALIDATION_FAILED`. `field`는 `deviceToken`이다. 저장하지 않고, 그 로그인에 있던 등록은 그대로다. 500자는 받는다 |

## API
요청과 성공 응답의 모양은 바뀌지 않는다. 아래 오류가 더해진다.

| API | 더하는 오류 |
|---|---|
| `POST /api/v1/families/{familyId}/pets` | 409 `PET_LIMIT_REACHED` |
| `DELETE /api/v1/families/{familyId}/star-pets/{petId}` | 409 `PET_LIMIT_REACHED` |
| `POST /api/v1/families` | 409 `FAMILY_LIMIT_REACHED` |
| `POST /api/v1/families/{familyId}/members` | 409 `FAMILY_LIMIT_REACHED` |
| `POST /api/v1/families/{familyId}/medicines` | 409 `MEDICINE_LIMIT_REACHED` |
| `POST /api/v1/families/{familyId}/pets/{petId}/prescriptions` | 400 `DEFAULT_VALIDATION_FAILED`, `field`는 `doseTimes` |
| `PUT /api/v1/families/{familyId}/pets/{petId}/prescriptions/{prescriptionId}` | 400 `DEFAULT_VALIDATION_FAILED`, `field`는 `doseTimes` |
| `PUT /api/v1/device-token` | 400 `DEFAULT_VALIDATION_FAILED`, `field`는 `deviceToken` |

새 오류 코드의 메시지는 아래와 같다.

| 오류 코드 | 메시지 |
|---|---|
| `PET_LIMIT_REACHED` | 한 가족의 반려동물은 6마리까지입니다. |
| `FAMILY_LIMIT_REACHED` | 한 사람이 속하는 가족은 5개까지입니다. |
| `MEDICINE_LIMIT_REACHED` | 한 가족의 약은 50개까지입니다. |

## 데이터 변경
없음. 세는 쿼리는 이미 있는 인덱스(`ix_pet_family_id`, `ix_medicine_family_id`, `ix_family_member_member_id`)를 쓴다.
