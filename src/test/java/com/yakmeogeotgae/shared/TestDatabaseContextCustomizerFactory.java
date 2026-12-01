package com.yakmeogeotgae.shared;

import java.util.List;
import java.util.Map;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;
import org.springframework.util.StringUtils;

/**
 * 모든 Spring 테스트의 DB를 정한다. {@code META-INF/spring.factories}에 등록한다.
 *
 * <p>
 * 테스트는 스키마를 새로 만들고 데이터를 지운다. 그래서 가장 높은 우선순위로 넣어, 앱의 DB 접속 정보({@code SPRING_DATASOURCE_*})가 있는
 * 셸에서도 그 DB를 쓰지 않는다. 기본은 H2(PostgreSQL 모드)와 JPA의 스키마이고(ADR-0004), 외부 DB는 {@code TEST_DB_URL},
 * {@code TEST_DB_USERNAME}, {@code TEST_DB_PASSWORD}로만 받아 Flyway의 스키마를 검증한다. CI가 이 방법을 쓴다.
 */
class TestDatabaseContextCustomizerFactory implements ContextCustomizerFactory {

    private static final String H2_URL = "jdbc:h2:mem:yakmeogeotgae-test"
        + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH";

    static Map<String, Object> databaseProperties(Map<String, String> environmentVariables) {
        String externalUrl = environmentVariables.get("TEST_DB_URL");

        if (!StringUtils.hasText(externalUrl)) {
            return properties(H2_URL, "sa", "", false, "create-drop");
        }
        return properties(
            externalUrl,
            environmentVariables.getOrDefault("TEST_DB_USERNAME", ""),
            environmentVariables.getOrDefault("TEST_DB_PASSWORD", ""),
            true,
            "validate"
        );
    }

    private static Map<String, Object> properties(
        String url,
        String username,
        String password,
        boolean flywayEnabled,
        String ddlAuto
    ) {
        return Map.of(
            "spring.datasource.url",
            url,
            "spring.datasource.username",
            username,
            "spring.datasource.password",
            password,
            "spring.flyway.enabled",
            String.valueOf(flywayEnabled),
            "spring.jpa.hibernate.ddl-auto",
            ddlAuto
        );
    }

    @Override
    public ContextCustomizer createContextCustomizer(
        Class<?> testClass,
        List<ContextConfigurationAttributes> configAttributes
    ) {
        return new TestDatabaseCustomizer(databaseProperties(System.getenv()));
    }

    /** record의 equals가 같은 설정의 테스트끼리 컨텍스트를 다시 쓰게 한다. */
    private record TestDatabaseCustomizer(Map<String, Object> properties) implements ContextCustomizer {

        @Override
        public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
            context.getEnvironment()
                .getPropertySources()
                .addFirst(new MapPropertySource("testDatabase", properties));
        }

    }

}
