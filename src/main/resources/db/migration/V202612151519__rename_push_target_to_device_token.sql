-- notification: 푸시 대상을 기기 토큰으로 이름을 바꾼다. 행은 없다.
ALTER TABLE push_target RENAME TO device_token;

-- V1에서 PostgreSQL이 이름을 붙인 기본 키, CHECK, NOT NULL, ID 시퀀스
ALTER TABLE device_token RENAME CONSTRAINT push_target_pkey TO device_token_pkey;
ALTER TABLE device_token RENAME CONSTRAINT push_target_status_check TO device_token_status_check;
ALTER TABLE device_token RENAME CONSTRAINT push_target_id_not_null TO device_token_id_not_null;
ALTER TABLE device_token RENAME CONSTRAINT push_target_created_at_not_null TO device_token_created_at_not_null;
ALTER TABLE device_token RENAME CONSTRAINT push_target_updated_at_not_null TO device_token_updated_at_not_null;
ALTER TABLE device_token RENAME CONSTRAINT push_target_status_not_null TO device_token_status_not_null;
ALTER SEQUENCE push_target_id_seq RENAME TO device_token_id_seq;

-- refresh_token_id: 기기 토큰이 딸린 로그인. fcm_token: FCM이 정한 값이라 길이를 제한하지 않는다.
ALTER TABLE device_token
    ADD COLUMN refresh_token_id BIGINT NOT NULL,
    ADD COLUMN fcm_token        TEXT   NOT NULL,
    ADD CONSTRAINT fk_device_token_refresh_token FOREIGN KEY (refresh_token_id) REFERENCES refresh_token (id),
    ADD CONSTRAINT uk_device_token_refresh_token UNIQUE (refresh_token_id),
    ADD CONSTRAINT uk_device_token_fcm_token UNIQUE (fcm_token);
