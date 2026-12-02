package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class JwtPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(BindingConfiguration.class);

    @Covers("15:AC-20")
    @Test
    void 서명_비밀_값이_32바이트_이상이면_앱이_시작한다() {
        runner.withPropertyValues("jwt.secret=" + "a".repeat(32))
            .run(context -> assertThat(context).hasNotFailed());
    }

    @Covers("15:AC-20")
    @Test
    void 서명_비밀_값이_없으면_앱이_시작하지_못한다() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Covers("15:AC-20")
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void 서명_비밀_값이_비었거나_32바이트보다_짧으면_앱이_시작하지_못한다(String secret) {
        assertThat(secret.getBytes().length).isLessThan(32);

        runner.withPropertyValues("jwt.secret=" + secret)
            .run(context -> assertThat(context).hasFailed());
    }

    @Configuration
    @EnableConfigurationProperties(JwtProperties.class)
    static class BindingConfiguration {

    }

}
