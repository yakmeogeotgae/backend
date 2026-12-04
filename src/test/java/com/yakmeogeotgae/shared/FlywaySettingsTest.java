package com.yakmeogeotgae.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Arrays;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.flyway.autoconfigure.FlywayProperties;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/**
 * 앱의 Flyway 설정으로, 병합 순서가 버전 순서와 다른 마이그레이션이 이미 있는 DB와 빈 DB에 모두 적용되는지 확인한다. 앱의 스키마가 아닌 테스트용 마이그레이션을 테스트마다 새 메모리 H2에
 * 적용한다.
 */
class FlywaySettingsTest {

    private static final String APPLIED = "classpath:migrationfixture/applied";
    private static final String ADDED = "classpath:migrationfixture/added";
    private static final String LATER = "202612041000";
    private static final String EARLIER = "202612040900";

    private final String url = "jdbc:h2:mem:flyway-settings-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";

    @Covers("70:AC-3")
    @Test
    void 늦은_일시가_적용된_DB에_이른_일시의_마이그레이션이_더해지면_이른_일시도_적용된다() throws IOException {
        flyway(APPLIED).migrate();

        flyway(APPLIED, ADDED).migrate();

        assertThat(appliedVersions()).containsExactlyInAnyOrder(LATER, EARLIER);
    }

    @Covers("70:AC-4")
    @Test
    void 빈_DB에_서로_다른_테이블을_고치는_두_마이그레이션을_함께_적용한다() throws IOException {
        flyway(APPLIED, ADDED).migrate();

        assertThat(appliedVersions()).containsExactly(EARLIER, LATER);
    }

    private String[] appliedVersions() throws IOException {
        return Arrays.stream(flyway(APPLIED, ADDED).info().applied())
            .map(MigrationInfo::getVersion)
            .map(Object::toString)
            .toArray(String[]::new);
    }

    private Flyway flyway(String... locations) throws IOException {
        return Flyway.configure()
            .dataSource(url, "sa", "")
            .locations(locations)
            .outOfOrder(appSettings().isOutOfOrder())
            .load();
    }

    private static FlywayProperties appSettings() throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        new YamlPropertySourceLoader().load("application.yml", new ClassPathResource("application.yml"))
            .forEach(environment.getPropertySources()::addLast);
        return Binder.get(environment)
            .bindOrCreate("spring.flyway", FlywayProperties.class);
    }

}
