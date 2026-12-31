-- prescription: 며칠마다의 기준일을 더한다. 처방을 걸 때의 기준일은 시작일이다.
ALTER TABLE prescription
    ADD COLUMN interval_start_date DATE;

UPDATE prescription
SET interval_start_date = start_date
WHERE repeat_type = 'EVERY_N_DAYS';

-- prescription_dose_time: 처방을 수정하면 복용 시각을 삭제 상태로 바꾸고 새로 넣는다.
-- 뺀 시각을 다시 넣을 수 있게, 같은 시각의 금지(R-MED-5)를 삭제되지 않은 행에만 건다.
ALTER TABLE prescription_dose_time
    DROP CONSTRAINT uk_prescription_dose_time;

CREATE UNIQUE INDEX uk_prescription_dose_time
    ON prescription_dose_time (prescription_id, dose_time)
    WHERE status = 'ACTIVE';
