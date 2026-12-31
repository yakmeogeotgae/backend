package com.yakmeogeotgae.auth.external;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class KakaoPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(BindingConfiguration.class)
        .withPropertyValues("kakao.app-id=12345");

    @Test
    void 어드민_키가_비면_시작하지_못한다() {
        runner.withPropertyValues("kakao.admin-key= ")
            .run(
                context -> assertThat(context).getFailure()
                    .rootCause()
                    .hasMessageContaining("KAKAO_ADMIN_KEY")
            );
    }

    @Test
    void 어드민_키에_헤더로_보낼_수_없는_문자가_있으면_시작하지_못하고_오류에_키가_없다() {
        runner.withPropertyValues("kakao.admin-key=SECRET\nkey")
            .run(context -> {
                assertThat(context).getFailure().rootCause().hasMessageContaining("KAKAO_ADMIN_KEY");
                assertThat(messagesOf(context.getStartupFailure())).doesNotContain("SECRET");
            });
    }

    private static String messagesOf(Throwable e) {
        return Stream.iterate(e, current -> current != null, Throwable::getCause)
            .map(String::valueOf)
            .reduce("", (left, right) -> left + "\n" + right);
    }

    @Configuration
    @EnableConfigurationProperties(KakaoProperties.class)
    static class BindingConfiguration {

    }

}
