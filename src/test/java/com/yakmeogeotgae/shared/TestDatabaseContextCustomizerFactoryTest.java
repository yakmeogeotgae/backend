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
                "jdbc:h2:mem:yakmeogeotgae-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;TIME ZONE=Asia/Seoul"
            ),
            entry("spring.datasource.username", "sa"),
            entry("spring.datasource.password", ""),
            entry("spring.flyway.enabled", "false"),
            entry("spring.jpa.hibernate.ddl-auto", "create-drop")
        );
    }

}
