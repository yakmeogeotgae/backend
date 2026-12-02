package com.yakmeogeotgae.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.util.Map;
import org.junit.jupiter.api.Test;

class TestDatabaseContextCustomizerFactoryTest {

    @Covers("9:AC-5")
    @Test
    void 테스트_전용_DB_주소가_없으면_앱의_DB_접속_정보가_있어도_H2를_쓴다() {
        Map<String, String> environmentVariables = Map.of(
            "SPRING_DATASOURCE_URL",
            "jdbc:postgresql://outside/app",
            "SPRING_DATASOURCE_USERNAME",
            "outside"
        );

        Map<String, Object> properties = TestDatabaseContextCustomizerFactory.databaseProperties(environmentVariables);

        assertThat(properties).containsOnly(
            entry(
                "spring.datasource.url",
                "jdbc:h2:mem:yakmeogeotgae-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
            ),
            entry("spring.datasource.username", "sa"),
            entry("spring.datasource.password", ""),
            entry("spring.flyway.enabled", "false"),
            entry("spring.jpa.hibernate.ddl-auto", "create-drop")
        );
    }

    @Covers("9:AC-6")
    @Test
    void 테스트_전용_DB_주소가_있으면_그_DB에서_Flyway의_스키마를_검증한다() {
        Map<String, String> environmentVariables = Map.of(
            "TEST_DB_URL",
            "jdbc:postgresql://localhost:5432/app_test",
            "TEST_DB_USERNAME",
            "tester",
            "TEST_DB_PASSWORD",
            "test-only"
        );

        Map<String, Object> properties = TestDatabaseContextCustomizerFactory.databaseProperties(environmentVariables);

        assertThat(properties).containsOnly(
            entry("spring.datasource.url", "jdbc:postgresql://localhost:5432/app_test"),
            entry("spring.datasource.username", "tester"),
            entry("spring.datasource.password", "test-only"),
            entry("spring.flyway.enabled", "true"),
            entry("spring.jpa.hibernate.ddl-auto", "validate")
        );
    }

}
