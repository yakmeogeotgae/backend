-- prescription: 반려동물, 약, 반복 일정, 시작일, 끝나는 날을 더한다. 이 앞에는 처방을 거는 기능이 없어 행이 없다.
ALTER TABLE prescription
    ADD COLUMN pet_id        BIGINT      NOT NULL,
    ADD COLUMN medicine_id   BIGINT      NOT NULL,
    ADD COLUMN repeat_type   VARCHAR(30) NOT NULL,
    ADD COLUMN weekdays      VARCHAR(70),
    ADD COLUMN interval_days INTEGER,
    ADD COLUMN day_of_month  INTEGER,
    ADD COLUMN start_date    DATE        NOT NULL,
    ADD COLUMN end_date      DATE,
    ADD CONSTRAINT fk_prescription_pet FOREIGN KEY (pet_id) REFERENCES pet (id),
    ADD CONSTRAINT fk_prescription_medicine FOREIGN KEY (medicine_id) REFERENCES medicine (id);

CREATE INDEX ix_prescription_pet_id_medicine_id ON prescription (pet_id, medicine_id);

-- prescription_dose_time: 처방의 복용 시각과 양. 엔티티가 아닌 값이라 BaseEntity의 컬럼이 없다. 한 처방에 같은 시각이 없다(R-MED-5).
CREATE TABLE prescription_dose_time (
    prescription_id BIGINT        NOT NULL,
    dose_time       TIME          NOT NULL,
    amount          NUMERIC(4, 1) NOT NULL,
    CONSTRAINT pk_prescription_dose_time PRIMARY KEY (prescription_id, dose_time),
    CONSTRAINT fk_prescription_dose_time_prescription
        FOREIGN KEY (prescription_id) REFERENCES prescription (id)
);
