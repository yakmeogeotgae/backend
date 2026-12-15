# 투약 (medication)

- 상태: 승인

## 용어
| 한국어 | 영어 | 뜻 |
|---|---|---|
| 약 | `Medicine` | 가족의 약 목록에 있는 항목 |
| 약 이름 | `MedicineName` | 가족 안에서 약을 구분하는 이름 |
| 메모 | `memo` | 약에 선택해서 적는 글 |
| 단위 | `DoseUnit` | 약의 양을 세는 단위 |
| 처방 | `Prescription` | 반려동물에게 건 약 |
| 반복 일정 | `RepeatRule` | 처방의 약을 먹이는 날을 정하는 방식 |
| 매일 | `DAILY` | 날마다 먹이는 반복 일정 |
| 요일 지정 | `WEEKDAYS` | 고른 요일에 먹이는 반복 일정 |
| 며칠마다 | `EVERY_N_DAYS` | 기준일부터 정한 날수마다 먹이는 반복 일정 |
| 기준일 | `intervalStartDate` | 며칠마다에서 날수를 세기 시작하는 날. 처방을 걸 때와 다시 활성화할 때는 시작일이고, 수정할 때는 고른 다음에 먹일 날이다 |
| 매달 같은 날 | `MONTHLY` | 매달 고른 날짜에 먹이는 반복 일정 |
| 복용 시각 | `DoseTime` | 처방에서 정한, 하루 중 먹이는 시각과 그 시각의 양 |
| 양 | `amount` | 한 번에 먹이는 약의 양. 단위는 약의 단위다 |
| 시작일 | `startDate` | 처방의 약을 먹이기 시작하는 날 |
| 끝나는 날 | `endDate` | 처방의 약을 마지막으로 먹이는 날. 선택 |
| 진행 중 | `Active` | 복용을 만드는 처방의 상태 |
| 종료 | `Ended` | 복용을 더 만들지 않는 처방의 상태 |
| 종료한 시각 | `endedAt` | 처방을 종료한 시각 |
| 다시 활성화 | `reactivate` | 종료한 처방을 진행 중으로 바꾸는 일 |
| 복용 | `Dose` | 처방에 따라 예정 시각에 먹이는 한 번 |
| 아직 먹이지 않음 | `Pending` | 기록이 없고 놓침이 아닌 복용 |
| 먹임 | `Given` | 먹였다고 기록한 복용 |
| 건너뜀 | `Skipped` | 일부러 먹이지 않기로 한 복용 |
| 놓침 | `Missed` | 정한 시간이 지나도록 기록이 없는 복용 |
| 날짜의 표시 | `DoseMark` | 달력의 날짜 하나에 보이는 놓침(`MISSED`)이나 완료(`COMPLETED`) |
| 완료 | `Completed` | 복용을 모두 먹였거나 건너뛴 날의 표시 |
| 기록 | `DoseRecord` | 사람이 복용에 남긴 먹임이나 건너뛰기 |
| 기록의 종류 | `type` | 기록이 먹임인지 건너뛰기인지 |
| 사유 | `reason` | 건너뛸 때 선택해서 적는 글 |
| 누른 사람 | `recorder` | 기록을 남긴 회원 |
| 늦은 기록 | `LateRecord` | 놓친 복용에 나중에 남긴 먹임 기록 |
| 취소 | `cancel` | 기록을 남긴 회원이 그 기록을 없애는 일 |
| 예정 시각 | `scheduledAt` | 복용을 먹이기로 한 시각 |
| 누른 시각 | `recordedAt` | 사람이 기록을 남긴 시각 |
| 실제 먹인 시각 | `givenAt` | 사람이 따로 고른, 약을 먹인 시각 |

## 관계
- 가족 하나는 약 목록 하나를 가지고, 약 목록은 약을 여러 개 가진다.
- 처방 하나는 약 하나와 반려동물 하나를 잇는다. 약과 반려동물은 같은 가족에 속한다.
- 처방 하나는 반복 일정 하나와 복용 시각을 하나 이상 가진다.
- 처방 하나에서 복용이 여러 개 생긴다.
- 복용 하나는 기록을 많아야 하나 가진다.
- 기록은 남긴 회원을 가리킨다.

## 애그리거트
### 약 (`Medicine`, 루트: 약)
#### 속성
- 가족 id (`familyId`): 가족을 가리키는 식별자 (R-MED-1)
- 약 이름 (`name`): 값 객체 `MedicineName`. 길이와 문자의 규칙을 스스로 지킨다 (R-MED-2)
- 단위 (`unit`): `TABLET`, `ML`, `MG`, `PACKET`, `CAPSULE`, `DROP`, `PIECE`, `SPOON`, `TIMES` (R-MED-4)
- 메모 (`memo`): 선택. 길이의 규칙을 스스로 지킨다 (R-MED-18)

#### 행위
- 등록 (`register`): 가족, 약 이름, 단위, 메모를 받는다 (R-MED-1, R-MED-2, R-MED-4, R-MED-18)
- 수정 (`update`): 약 이름, 단위, 메모를 받는다. 처방한 적이 있으면 이름과 단위를 바꾸지 않는다 (R-MED-2, R-MED-3, R-MED-4, R-MED-18)
- 삭제 (`delete`): 처방한 적이 없는 약만 삭제한다. 삭제한 처방은 처방한 적으로 세지 않는다 (R-MED-3, R-MED-17)

#### 규칙
- R-MED-1: 약 목록은 가족 사이에 공유하지 않는다 (`policy/prescription.md` RX-2 약 목록의 소유)
- R-MED-2: 약 이름은 이름의 규칙을 지키고, 한 가족 안에서 겹치지 않는다 (`policy/prescription.md` RX-16 약 이름)
- R-MED-3: 처방한 적이 있는 약은 이름과 단위가 바뀌지 않고 삭제되지 않는다 (`policy/prescription.md` RX-22 약 수정, RX-19 약 삭제)
- R-MED-4: 단위와 양은 정한 범위의 값이다 (`policy/prescription.md` RX-15 용량 단위와 양)
- R-MED-17: 약을 삭제하는 일은 가족장만 한다 (`policy/prescription.md` RX-18 약과 처방의 관리 권한)
- R-MED-18: 약의 메모는 정한 길이 안이다 (`policy/prescription.md` RX-10 약 정보)

### 처방 (`Prescription`, 루트: 처방)
#### 속성
- 반려동물 id (`petId`): 반려동물을 가리키는 식별자
- 약 id (`medicineId`): 약을 가리키는 식별자
- 반복 일정 (`repeatRule`): 값 객체 `RepeatRule` (R-MED-21)
- 시작일 (`startDate`): R-MED-19
- 끝나는 날 (`endDate`): 선택 (R-MED-20)
- 상태 (`progressStatus`): `ACTIVE`, `ENDED` (R-MED-6)
- 종료한 시각 (`endedAt`): 종료한 처방에만 있다
- 복용 시각 (`PrescriptionDoseTime`): 처방의 엔티티. 하나 이상 (R-MED-5)

#### 행위
- 걸기 (`prescribe`): 반려동물, 약, 반복 일정, 복용 시각, 시작일, 끝나는 날을 받는다 (R-MED-4, R-MED-5, R-MED-6, R-MED-19, R-MED-20, R-MED-21)
- 수정 (`update`): 진행 중인 처방의 반복 일정, 복용 시각, 끝나는 날을 받아 바꾼다. 반려동물, 약, 시작일은 바꾸지 않는다 (R-MED-4, R-MED-5, R-MED-9, R-MED-20, R-MED-21, R-MED-22, R-MED-23)
- 종료 (`end`): 진행 중인 처방을 종료로 바꾸고 종료한 시각을 남긴다. 처방은 지우지 않는다. 끝나는 날이 지난 처방은 서버가 종료한다 (R-MED-9, R-MED-24, R-MED-28)
- 다시 활성화 (`reactivate`): 종료한 처방을 진행 중으로 바꾸고 종료한 시각을 비운다. 다시 활성화한 날의 다음 날을 시작일과 며칠마다의 기준일로 하고, 새 시작일보다 앞인 끝나는 날은 비운다. 반려동물, 약, 복용 시각은 바꾸지 않는다 (R-MED-6, R-MED-25)
- 삭제: 사람이 남긴 기록이 없을 때만 삭제한다. 복용 시각과 복용도 함께 삭제한다 (R-MED-10)

#### 규칙
- R-MED-5: 한 처방에는 같은 복용 시각이 없다 (`policy/prescription.md` RX-11 반복 일정)
- R-MED-6: 한 반려동물의 같은 약은 진행 중인 처방이 많아야 하나다 (`policy/prescription.md` RX-17 같은 약의 중복 처방)
- R-MED-9: 처방을 수정하거나 종료해도 지난 복용과 이미 남긴 기록은 바뀌거나 없어지지 않는다. 반려동물을 별로 보낼 때는 R-PET-4를 따른다 (`policy/prescription.md` RX-14 처방 수정, RX-21 종료할 때 남은 복용, RX-7 종료한 처방의 기록)
- R-MED-10: 사람이 남긴 기록이 있는 처방은 삭제하지 않는다 (`policy/prescription.md` RX-20 잘못 건 처방의 삭제)
- R-MED-19: 처방의 시작일은 처방을 건 날보다 앞이 아니다 (`policy/prescription.md` RX-12 시작일)
- R-MED-20: 처방의 끝나는 날은 시작일보다 앞이 아니다 (티켓 담당자의 결정, #123)
- R-MED-21: 반복 일정은 정한 범위의 값이다 (`policy/prescription.md` RX-11 반복 일정, 티켓 담당자의 결정, #123)
- R-MED-22: 처방을 수정할 때 끝나는 날은 오늘보다 앞이 아니다 (`policy/prescription.md` RX-14 처방 수정)
- R-MED-23: 처방을 며칠마다로 수정할 때 기준일은 오늘보다 뒤다 (`policy/prescription.md` RX-14 처방 수정)
- R-MED-24: 진행 중인 처방은 끝나는 날의 다음 날 0시에 종료한다 (`policy/prescription.md` RX-13 끝나는 날과 자동 종료, 티켓 담당자의 결정, #131)
- R-MED-25: 다시 활성화한 처방의 시작일은 다시 활성화한 날의 다음 날이고, 새 시작일보다 앞인 끝나는 날은 남지 않는다 (`policy/prescription.md` RX-8 재활성화의 시작)

### 복용 시각 (`PrescriptionDoseTime`, 처방의 엔티티)
#### 속성
- 처방 id (`prescriptionId`): 처방을 가리키는 식별자
- 시각과 양 (`doseTime`): 값 객체 `DoseTime` (R-MED-5)

### 복용 시각 (`DoseTime`, 값 객체)
#### 속성
- 시각 (`time`): 하루 중 먹이는 시각 (R-MED-5)
- 양 (`amount`): 양의 규칙을 스스로 지킨다 (R-MED-4)

### 반복 일정 (`RepeatRule`, 값 객체)
#### 속성
- 반복 방식 (`repeatType`): `DAILY`, `WEEKDAYS`, `EVERY_N_DAYS`, `MONTHLY` (R-MED-21)
- 요일 (`weekdays`): 요일 지정만 가진다 (R-MED-21)
- 날수 (`intervalDays`): 며칠마다만 가진다 (R-MED-21)
- 기준일 (`intervalStartDate`): 며칠마다만 가진다. 이 날부터 날수를 센다 (R-MED-21)
- 날짜 (`dayOfMonth`): 매달 같은 날만 가진다 (R-MED-21)

### 복용 (`Dose`, 루트: 복용)
#### 속성
- 처방 id (`prescriptionId`): 처방을 가리키는 식별자 (R-MED-12)
- 예정 시각 (`scheduledAt`): 복용을 먹이기로 한 시각 (R-MED-26)
- 양 (`amount`): 복용을 만든 때의 처방의 양 (R-MED-4)

#### 행위
- 만들기 (`schedule`): 처방, 날짜, 복용 시각을 받는다 (R-MED-26)
- 상태 확인 (`progressStatusAt`): 지금 시각과 기록의 종류를 받아 먹임(`GIVEN`), 건너뜀(`SKIPPED`), 아직 먹이지 않음(`PENDING`), 놓침(`MISSED`) 중 하나를 알려 준다. 기록이 있으면 지금 시각과 관계없이 그 기록의 종류다 (R-MED-16)
- 기록 (`record`): 누른 사람, 기록의 종류, 사유, 지금 시각을 받아 기록을 남긴다. 먹임은 예정 시각 1시간 전부터, 건너뛰기는 예정한 날의 0시부터 예정한 날의 밤 12시까지 남긴다 (R-MED-11, R-MED-13, R-MED-27)
- 기록 취소 (`cancelRecord`): 기록, 취소하는 회원, 지금 시각을 받아 기록을 없앤다. 기록을 남긴 회원만 예정한 날의 밤 12시까지 취소한다. 취소한 뒤의 상태는 기록이 없는 복용과 같다 (R-MED-13, R-MED-15, R-MED-16)
- 삭제: 처방을 삭제할 때 함께 삭제한다. 처방을 종료할 때는 종료한 시각 뒤의 기록 없는 복용을 삭제한다. 반려동물을 별로 보낼 때는 아직 먹이지 않은(`PENDING`) 복용을 삭제한다 (R-MED-10, R-MED-28, R-PET-4)

#### 규칙
- R-MED-26: 진행 중인 처방은 반복 일정에 맞는 날의 복용 시각마다 복용이 하나다. 서버는 그날 0시에 만들고, 0시 뒤에 건 처방의 오늘 복용은 걸 때 만든다. 시작일 앞과 끝나는 날 뒤의 날에는 만들지 않는다. 삭제한 가족의 처방에는 만들지 않는다 (`policy/prescription.md` RX-11 반복 일정, RX-13 끝나는 날과 자동 종료, `policy/family.md` FAM-16 가족 삭제, ADR-0022)
- R-MED-7: 시작일 전, 처방을 건 시점의 앞, 종료한 기간에 해당하는 복용은 생기지 않는다 (`policy/prescription.md` RX-12 시작일, RX-8 재활성화의 시작)
- R-MED-11: 복용 하나에서 기록은 많아야 하나이고, 먼저 남긴 것이 남는다 (`policy/dose.md` DOSE-3 동시 기록)
- R-MED-12: 복용은 반려동물마다 따로다 (`policy/dose.md` DOSE-9 여러 반려동물의 같은 약)
- R-MED-13: 먹임, 건너뛰기, 취소는 정한 시간 안에서만 한다 (`policy/dose.md` DOSE-12 미리 기록, DOSE-14 기록의 기한, DOSE-15 건너뛰기, DOSE-7 취소)
- R-MED-14: 실제 먹인 시각은 정한 범위 안이다 (`policy/dose.md` DOSE-13 실제 먹인 시각)
- R-MED-15: 기록은 남긴 사람만 취소하고, 취소한 기록은 없어진다 (`policy/dose.md` DOSE-7 취소)
- R-MED-16: 기록이 없는 복용의 상태는 예정 시각에서 지난 시간이 정한다 (`policy/dose.md` DOSE-5 놓침의 기준, DOSE-8 취소 뒤의 상태)
- R-MED-27: 건너뛰기의 사유는 선택이고 정한 길이 안이다 (`policy/dose.md` DOSE-15 건너뛰기)
- R-MED-28: 처방을 종료할 때, 예정 시각이 종료한 시각보다 뒤이고 기록이 없는 복용은 삭제한다. 별로 보내며 종료하는 처방의 복용은 `policy/pet.md` PET-6 별로 보내기를 따른다 (`policy/prescription.md` RX-21 종료할 때 남은 복용)

### 기록 (`DoseRecord`, 복용의 엔티티)
#### 속성
- 복용 id (`doseId`): 복용을 가리키는 식별자
- 누른 사람 id (`recorderId`): 기록을 남긴 회원을 가리키는 식별자
- 종류 (`type`): `GIVEN`, `SKIPPED`
- 사유 (`reason`): 선택. 길이의 규칙을 스스로 지킨다 (R-MED-27)
- 누른 시각 (`recordedAt`)

## 규칙
- R-MED-28: 날짜의 표시는 그날의 복용에 놓침이 하나라도 있으면 놓침이고, 모두 먹임이나 건너뜀이면 완료다. 그 밖의 날과 복용이 없는 날에는 표시가 없다 (`policy/dose.md` DOSE-10 기록 달력)
