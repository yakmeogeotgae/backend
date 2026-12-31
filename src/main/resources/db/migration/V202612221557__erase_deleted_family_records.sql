-- 가족에 딸린 행을 지울 때 외래 키를 확인하는 인덱스. 없으면 복용 하나마다 기록과 잔소리를 처음부터 끝까지 읽는다.
CREATE INDEX ix_dose_record_dose_id ON dose_record (dose_id);
CREATE INDEX ix_nudge_dose_id ON nudge (dose_id);
CREATE INDEX ix_dose_prescription_id ON dose (prescription_id);

-- 탈퇴한 회원의 확인하지 않은 내보내짐 안내를 없앤다. 볼 사람이 없다.
UPDATE family_member
SET removal_notice_pending = FALSE
WHERE removal_notice_pending
  AND member_id IN (SELECT id FROM member WHERE status = 'DELETED');

-- 이미 삭제한 가족에 딸린 행을 지운다. 외래 키로 가리키는 쪽부터 지운다.
DELETE FROM nudge_receiver
WHERE nudge_id IN (
    SELECT nudge.id FROM nudge
    JOIN family ON family.id = nudge.family_id
    WHERE family.status = 'DELETED'
);

DELETE FROM nudge
WHERE family_id IN (SELECT id FROM family WHERE status = 'DELETED');

DELETE FROM dose_record
WHERE dose_id IN (
    SELECT dose.id FROM dose
    JOIN prescription ON prescription.id = dose.prescription_id
    JOIN pet ON pet.id = prescription.pet_id
    JOIN family ON family.id = pet.family_id
    WHERE family.status = 'DELETED'
);

DELETE FROM dose
WHERE prescription_id IN (
    SELECT prescription.id FROM prescription
    JOIN pet ON pet.id = prescription.pet_id
    JOIN family ON family.id = pet.family_id
    WHERE family.status = 'DELETED'
);

DELETE FROM prescription_dose_time
WHERE prescription_id IN (
    SELECT prescription.id FROM prescription
    JOIN pet ON pet.id = prescription.pet_id
    JOIN family ON family.id = pet.family_id
    WHERE family.status = 'DELETED'
);

DELETE FROM prescription
WHERE pet_id IN (
    SELECT pet.id FROM pet
    JOIN family ON family.id = pet.family_id
    WHERE family.status = 'DELETED'
);

DELETE FROM medicine
WHERE family_id IN (SELECT id FROM family WHERE status = 'DELETED');

DELETE FROM pet
WHERE family_id IN (SELECT id FROM family WHERE status = 'DELETED');

DELETE FROM invite_code
WHERE family_id IN (SELECT id FROM family WHERE status = 'DELETED');

-- 확인하지 않은 안내가 남은 구성원과 그 가족의 행은 남긴다. 안내에 가족 이름을 쓴다.
DELETE FROM family_member
WHERE NOT removal_notice_pending
  AND family_id IN (SELECT id FROM family WHERE status = 'DELETED');

DELETE FROM family
WHERE status = 'DELETED'
  AND NOT EXISTS (SELECT 1 FROM family_member WHERE family_member.family_id = family.id);
