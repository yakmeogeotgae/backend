package com.yakmeogeotgae.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** CI에서는 Flyway가 만든 스키마를 확인한다. JPA의 스키마 검증은 남는 컬럼과 null 허용 여부를 잡지 않는다. */
@IntegrationTest
class SchemaTest {

    private static final List<String> TABLES = List.of(
        "social_account",
        "device_login",
        "member",
        "family",
        "invite_code",
        "invite_attempt_limit",
        "pet",
        "medicine",
        "prescription",
        "dose",
        "nudge",
        "push_target"
    );

    private final JdbcTemplate jdbcTemplate;

    SchemaTest(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void 테이블은_12개이고_모두_BaseEntity의_컬럼만_가진다() {
        List<String> columns = jdbcTemplate.queryForList(
            """
                SELECT table_name || '.' || column_name || ' ' || is_nullable
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'
                """,
            String.class
        );

        List<String> expected = TABLES.stream()
            .flatMap(
                table -> Stream.of("id NO", "created_at NO", "updated_at NO", "status NO", "deleted_at YES")
                    .map(column -> table + "." + column)
            )
            .toList();
        assertThat(columns).containsExactlyInAnyOrderElementsOf(expected);
    }

    static List<String> tables() {
        return TABLES;
    }

    @ParameterizedTest
    @MethodSource("tables")
    void 식별자는_DB가_만들고_같은_식별자는_두_번_저장되지_않는다(String table) {
        insert(table, "ACTIVE");
        Long id = jdbcTemplate.queryForObject("SELECT id FROM " + table, Long.class);

        assertThat(id).isNotNull();
        assertThatThrownBy(
            () -> jdbcTemplate.update(
                "INSERT INTO " + table + " (id, created_at, updated_at, status) "
                    + "VALUES (?, current_timestamp, current_timestamp, 'ACTIVE')",
                id
            )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @MethodSource("tables")
    void 상태는_ACTIVE와_DELETED만_저장된다(String table) {
        assertThatCode(() -> {
            insert(table, "ACTIVE");
            insert(table, "DELETED");
        }).doesNotThrowAnyException();

        assertThatThrownBy(() -> insert(table, "UNKNOWN")).isInstanceOf(DataIntegrityViolationException.class);
    }

    private void insert(String table, String status) {
        jdbcTemplate.update(
            "INSERT INTO " + table + " (created_at, updated_at, status) "
                + "VALUES (current_timestamp, current_timestamp, ?)",
            status
        );
    }

}
