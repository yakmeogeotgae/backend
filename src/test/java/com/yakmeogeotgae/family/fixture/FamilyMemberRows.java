package com.yakmeogeotgae.family.fixture;

import org.springframework.jdbc.core.JdbcTemplate;

/** 가족장이 아닌 구성원을 참여 흐름 없이 DB에 직접 만든다. */
public final class FamilyMemberRows {

    private FamilyMemberRows() {
    }

    public static void insert(JdbcTemplate jdbcTemplate, Long familyId, Long memberId) {
        jdbcTemplate.update(
            """
                INSERT INTO family_member (created_at, updated_at, status, family_id, member_id, banned, removal_notice_pending)
                VALUES (CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'ACTIVE', ?, ?, FALSE, FALSE)
                """,
            familyId,
            memberId
        );
    }

}
