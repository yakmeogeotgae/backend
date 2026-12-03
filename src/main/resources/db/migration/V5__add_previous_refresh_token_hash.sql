-- auth: 재발급으로 교체한 직전 리프레시 토큰의 해시. 로그아웃에만 받는다(ADR-0011). 기존 행은 비워 둔다.
ALTER TABLE refresh_token
    ADD COLUMN previous_refresh_token_hash VARCHAR(64),
    ADD CONSTRAINT uk_refresh_token_previous_hash UNIQUE (previous_refresh_token_hash);
