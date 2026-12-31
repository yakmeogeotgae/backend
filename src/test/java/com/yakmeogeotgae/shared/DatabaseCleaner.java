package com.yakmeogeotgae.shared;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/** 로컬은 H2, CI는 PostgreSQL이라 두 DB의 문법을 쓴다. */
public class DatabaseCleaner implements BeforeEachCallback {

    @Override
    public void beforeEach(ExtensionContext context) throws SQLException {
        DataSource dataSource = SpringExtension.getApplicationContext(context)
            .getBean(DataSource.class);
        clean(dataSource);
    }

    /** JUnit 확장이 닿지 않는, 테스트가 직접 띄운 앱의 DB를 비울 때 쓴다. */
    public static void clean(DataSource dataSource) throws SQLException {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        List<String> tables = findTables(jdbcTemplate);

        if (isH2(dataSource)) {
            truncateOnH2(jdbcTemplate, tables);
            return;
        }
        jdbcTemplate.execute("TRUNCATE TABLE " + String.join(", ", tables) + " RESTART IDENTITY CASCADE");
    }

    /** Flyway의 이력은 스키마의 일부라 뺀다. */
    public static List<String> findTables(JdbcTemplate jdbcTemplate) {
        return jdbcTemplate.queryForList(
            """
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = 'public' AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history'
                """,
            String.class
        );
    }

    private static boolean isH2(DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            return connection.getMetaData()
                .getDatabaseProductName()
                .equals("H2");
        }
    }

    // H2는 테이블을 하나씩 비우고, 참조 무결성 검사를 꺼야 참조되는 테이블을 비울 수 있다.
    private static void truncateOnH2(JdbcTemplate jdbcTemplate, List<String> tables) {
        jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY FALSE");
        tables.forEach(table -> jdbcTemplate.execute("TRUNCATE TABLE " + table + " RESTART IDENTITY"));
        jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY TRUE");
    }

}
