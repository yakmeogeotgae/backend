-- medicine: 가족, 약 이름, 단위, 메모를 더한다. 이 앞에는 약을 등록하는 기능이 없어 행이 없다.
ALTER TABLE medicine
    ADD COLUMN family_id BIGINT       NOT NULL,
    ADD COLUMN name      VARCHAR(30)  NOT NULL,
    ADD COLUMN unit      VARCHAR(30)  NOT NULL,
    ADD COLUMN memo      VARCHAR(200),
    ADD CONSTRAINT fk_medicine_family FOREIGN KEY (family_id) REFERENCES family (id);

CREATE INDEX ix_medicine_family_id ON medicine (family_id);
