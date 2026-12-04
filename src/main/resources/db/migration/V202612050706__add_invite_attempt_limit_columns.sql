-- invite_attempt_limit: 회원과 풀리는 시각을 더한다. 이 앞에는 행을 만드는 기능이 없어 행이 없다. 회원 한 명에 입력 제한은 하나다.
ALTER TABLE invite_attempt_limit
    ADD COLUMN member_id     BIGINT NOT NULL,
    ADD COLUMN blocked_until TIMESTAMP(6),
    ADD CONSTRAINT fk_invite_attempt_limit_member FOREIGN KEY (member_id) REFERENCES member (id),
    ADD CONSTRAINT uk_invite_attempt_limit_member UNIQUE (member_id);

-- invite_attempt_failure: 최근의 틀린 입력의 시각. 엔티티가 아닌 값이라 BaseEntity의 컬럼이 없다.
CREATE TABLE invite_attempt_failure (
    invite_attempt_limit_id BIGINT       NOT NULL,
    failed_at               TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_invite_attempt_failure_limit
        FOREIGN KEY (invite_attempt_limit_id) REFERENCES invite_attempt_limit (id)
);

CREATE INDEX ix_invite_attempt_failure_limit_id ON invite_attempt_failure (invite_attempt_limit_id);
