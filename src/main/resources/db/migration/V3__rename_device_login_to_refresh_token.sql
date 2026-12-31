-- auth: 기기 로그인을 리프레시 토큰으로 이름만 바꾼다. 행과 값은 그대로다.
ALTER TABLE device_login RENAME TO refresh_token;

-- V2가 이름을 붙인 제약
ALTER TABLE refresh_token RENAME CONSTRAINT fk_device_login_member TO fk_refresh_token_member;
ALTER TABLE refresh_token RENAME CONSTRAINT uk_device_login_refresh_token_hash TO uk_refresh_token_hash;

-- V1에서 PostgreSQL이 이름을 붙인 기본 키, CHECK, ID 시퀀스
ALTER TABLE refresh_token RENAME CONSTRAINT device_login_pkey TO refresh_token_pkey;
ALTER TABLE refresh_token RENAME CONSTRAINT device_login_status_check TO refresh_token_status_check;
ALTER SEQUENCE device_login_id_seq RENAME TO refresh_token_id_seq;
