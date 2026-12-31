-- dose: 처방, 예정 시각, 양을 더한다. 이 앞에는 복용을 만드는 기능이 없어 행이 없다.
ALTER TABLE dose
    ADD COLUMN prescription_id BIGINT        NOT NULL,
    ADD COLUMN scheduled_at    TIMESTAMP(6)  NOT NULL,
    ADD COLUMN amount          NUMERIC(4, 1) NOT NULL,
    ADD CONSTRAINT fk_dose_prescription FOREIGN KEY (prescription_id) REFERENCES prescription (id);

-- 한 처방의 같은 예정 시각에 삭제하지 않은 복용은 하나다(R-MED-26).
CREATE UNIQUE INDEX uk_dose_prescription_scheduled_at
    ON dose (prescription_id, scheduled_at)
    WHERE status = 'ACTIVE';
