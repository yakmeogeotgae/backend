-- pet: 반려동물 상태와 별로 보낸 시각을 더한다. 이미 있는 행은 함께 있음(WITH_FAMILY)으로 채운다.
ALTER TABLE pet
    ADD COLUMN life_status     VARCHAR(30) NOT NULL DEFAULT 'WITH_FAMILY',
    ADD COLUMN sent_to_star_at TIMESTAMP(6);
