-- auth: Apple은 회원 ID(sub)의 최대 길이를 공개하지 않는다.
ALTER TABLE social_account
    ALTER COLUMN provider_member_id TYPE VARCHAR(255);
