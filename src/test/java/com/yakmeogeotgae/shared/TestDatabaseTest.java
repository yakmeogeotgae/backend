package com.yakmeogeotgae.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

/** 로컬과 CI는 DB가 달라서, 연결된 DB에 맞는 스키마 설정인지 확인한다(ADR-0004). CI가 PostgreSQL에 연결됐는지는 CI가 따로 확인한다. */
@IntegrationTest
class TestDatabaseTest {

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;
    private final Environment environment;

    TestDatabaseTest(DataSource dataSource, JdbcTemplate jdbcTemplate, Environment environment) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
        this.environment = environment;
    }

    @Covers({"AC-5", "AC-6"})
    @Test
    void H2면_PostgreSQL_모드와_JPA의_스키마를_쓰고_PostgreSQL이면_18과_Flyway의_스키마를_검증한다() throws SQLException {
        String schemaMode = environment.getProperty("spring.jpa.hibernate.ddl-auto");

        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData database = connection.getMetaData();

            if (database.getDatabaseProductName().equals("H2")) {
                assertThat(h2Mode()).isEqualTo("PostgreSQL");
                assertThat(schemaMode).isEqualTo("create-drop");
                assertThat(hasFlywayHistory()).isFalse();
            } else {
                assertThat(database.getDatabaseProductName()).isEqualTo("PostgreSQL");
                assertThat(database.getDatabaseMajorVersion()).isEqualTo(18);
                assertThat(schemaMode).isEqualTo("validate");
                assertThat(hasFlywayHistory()).isTrue();
            }
        }
    }

    private String h2Mode() {
        return jdbcTemplate.queryForObject(
            "SELECT setting_value FROM information_schema.settings WHERE setting_name = 'MODE'",
            String.class
        );
    }

    private boolean hasFlywayHistory() {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT count(*) FROM information_schema.tables WHERE lower(table_name) = 'flyway_schema_history'",
            Integer.class
        );

        return count > 0;
    }

}
