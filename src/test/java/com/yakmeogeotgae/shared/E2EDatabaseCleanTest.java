package com.yakmeogeotgae.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.jdbc.core.JdbcTemplate;

/** E2E 테스트도 DB를 비우는지 확인한다. 앞 테스트가 남긴 데이터를 확인하는 것이 대상이라 순서를 고정한다. */
@E2ETest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class E2EDatabaseCleanTest {

    private final JdbcTemplate jdbcTemplate;

    E2EDatabaseCleanTest(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Order(1)
    @Test
    void E2E_테스트가_저장한_데이터는_DB에_남는다() {
        jdbcTemplate.update("""
            INSERT INTO member (created_at, updated_at, status)
            VALUES (current_timestamp, current_timestamp, 'ACTIVE')
            """);

        assertThat(memberCount()).isEqualTo(1);
    }

    @Covers("AC-9")
    @Order(2)
    @Test
    void 앞의_E2E_테스트가_남긴_데이터는_다음_테스트가_시작할_때_없다() {
        assertThat(memberCount()).isZero();
    }

    private int memberCount() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM member", Integer.class);
    }

}
