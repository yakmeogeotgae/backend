-- pet: 가족, 종류, 이름, 아이콘을 더한다. 이 앞에는 반려동물을 등록하는 기능이 없어 행이 없다.
ALTER TABLE pet
    ADD COLUMN family_id BIGINT      NOT NULL,
    ADD COLUMN type      VARCHAR(30) NOT NULL,
    ADD COLUMN name      VARCHAR(30) NOT NULL,
    ADD COLUMN icon      VARCHAR(30) NOT NULL,
    ADD CONSTRAINT fk_pet_family FOREIGN KEY (family_id) REFERENCES family (id);

CREATE INDEX ix_pet_family_id ON pet (family_id);
