-- invite_code: 가족, 코드, 만료 시각을 더한다. 이 앞에는 초대 코드를 만드는 기능이 없어 행이 없다.
-- 가족 하나에 초대 코드는 하나이고(R-FAMILY-4), 서로 다른 가족의 코드는 같지 않다(R-FAMILY-9).
ALTER TABLE invite_code
    ADD COLUMN family_id  BIGINT       NOT NULL,
    ADD COLUMN code       VARCHAR(6)   NOT NULL,
    ADD COLUMN expires_at TIMESTAMP(6) NOT NULL,
    ADD CONSTRAINT fk_invite_code_family FOREIGN KEY (family_id) REFERENCES family (id),
    ADD CONSTRAINT uk_invite_code_family UNIQUE (family_id),
    ADD CONSTRAINT uk_invite_code_code UNIQUE (code);
