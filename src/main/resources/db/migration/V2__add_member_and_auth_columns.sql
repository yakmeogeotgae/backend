-- member
ALTER TABLE member
    ADD COLUMN nickname     VARCHAR(30) NOT NULL,
    ADD COLUMN profile_icon VARCHAR(30) NOT NULL;

-- auth
ALTER TABLE social_account
    ADD COLUMN member_id          BIGINT      NOT NULL,
    ADD COLUMN provider           VARCHAR(20) NOT NULL,
    ADD COLUMN provider_member_id VARCHAR(50) NOT NULL,
    ADD CONSTRAINT fk_social_account_member FOREIGN KEY (member_id) REFERENCES member (id),
    ADD CONSTRAINT uk_social_account_member UNIQUE (member_id),
    ADD CONSTRAINT uk_social_account_provider UNIQUE (provider, provider_member_id);

ALTER TABLE device_login
    ADD COLUMN member_id          BIGINT      NOT NULL,
    ADD COLUMN refresh_token_hash VARCHAR(64) NOT NULL,
    ADD CONSTRAINT fk_device_login_member FOREIGN KEY (member_id) REFERENCES member (id),
    ADD CONSTRAINT uk_device_login_refresh_token_hash UNIQUE (refresh_token_hash);
