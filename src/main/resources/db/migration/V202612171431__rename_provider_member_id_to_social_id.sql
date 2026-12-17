-- auth: 제공자 회원 ID를 소셜 식별자로 이름만 바꾼다. 행과 값은 그대로다.
ALTER TABLE social_account RENAME COLUMN provider_member_id TO social_id;

-- V2에서 PostgreSQL이 이름을 붙인 NOT NULL
ALTER TABLE social_account
    RENAME CONSTRAINT social_account_provider_member_id_not_null TO social_account_social_id_not_null;
