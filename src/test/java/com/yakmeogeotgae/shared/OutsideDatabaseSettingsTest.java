package com.yakmeogeotgae.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.test.context.TestPropertySource;

/**
 * 셸의 DB 설정이 테스트의 DB를 바꾸면 테스트가 그 DB의 데이터를 지운다. 테스트 안에서는 환경 변수를 만들 수 없어서, 환경 변수처럼 설정
 * 파일보다 앞서는 시스템 속성을 쓴다.
 */
@IntegrationTest
// 앞의 테스트가 만든 컨텍스트를 다시 쓰면 시스템 속성을 읽지 않아, 이 클래스만의 컨텍스트를 만든다.
@TestPropertySource(properties = "test.context=outside-database-settings")
class OutsideDatabaseSettingsTest {

    private final DataSource dataSource;
    private final Environment environment;

    OutsideDatabaseSettingsTest(DataSource dataSource, Environment environment) {
        this.dataSource = dataSource;
        this.environment = environment;
    }

    @BeforeAll
    static void setOutsideSettings() {
        System.setProperty("spring.datasource.url", "jdbc:h2:mem:outside");
        System.setProperty("spring.jpa.hibernate.ddl-auto", "none");
    }

    @AfterAll
    static void clearOutsideSettings() {
        System.clearProperty("spring.datasource.url");
        System.clearProperty("spring.jpa.hibernate.ddl-auto");
    }

    @Covers("9:AC-5")
    @Test
    void 테스트_전용이_아닌_DB_설정은_테스트의_DB를_바꾸지_못한다() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getURL()).doesNotContain("outside");
        }
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isIn("create-drop", "validate");
    }

}
