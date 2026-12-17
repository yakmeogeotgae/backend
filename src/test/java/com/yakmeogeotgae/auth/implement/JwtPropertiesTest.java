package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class JwtPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(BindingConfiguration.class);

    @Test
    void 서명_비밀_값이_31바이트이면_앱이_시작하지_못하고_32바이트이면_시작한다() {
        runner.withPropertyValues("jwt.secret=" + "a".repeat(31))
            .run(context -> assertThat(context).hasFailed());

        runner.withPropertyValues("jwt.secret=" + "a".repeat(32))
            .run(context -> assertThat(context).hasNotFailed());
    }

    @Configuration
    @EnableConfigurationProperties(JwtProperties.class)
    static class BindingConfiguration {

    }

}
