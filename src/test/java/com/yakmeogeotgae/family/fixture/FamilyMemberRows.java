package com.yakmeogeotgae.family.fixture;

import org.springframework.jdbc.core.JdbcTemplate;

/** 참여 기능이 아직 없어, 가족장이 아닌 구성원과 삭제된 구성원 기록은 DB에 직접 만든다. */
public final class FamilyMemberRows {

    private FamilyMemberRows() {
    }

    public static void insert(JdbcTemplate jdbcTemplate, Long familyId, Long memberId) {
        jdbcTemplate.update(
            """
                INSERT INTO family_member (created_at, updated_at, status, family_id, member_id)
                VALUES (CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'ACTIVE', ?, ?)
                """,
            familyId,
            memberId
        );
    }

    public static void delete(JdbcTemplate jdbcTemplate, Long familyId, Long memberId) {
        jdbcTemplate.update(
            """
                UPDATE family_member SET status = 'DELETED', deleted_at = CURRENT_TIMESTAMP
                WHERE family_id = ? AND member_id = ?
                """,
            familyId,
            memberId
        );
    }

}
