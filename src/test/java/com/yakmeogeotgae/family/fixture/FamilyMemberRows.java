package com.yakmeogeotgae.family.fixture;

import org.springframework.jdbc.core.JdbcTemplate;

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
