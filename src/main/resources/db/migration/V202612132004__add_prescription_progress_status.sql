-- prescription: 처방의 상태와 종료한 시각을 더한다. 이미 있는 행은 진행 중(ACTIVE)으로 채운다.
ALTER TABLE prescription
    ADD COLUMN progress_status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN ended_at        TIMESTAMP(6);
