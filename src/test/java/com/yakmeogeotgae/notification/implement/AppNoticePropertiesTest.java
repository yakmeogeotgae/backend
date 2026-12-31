package com.yakmeogeotgae.notification.implement;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.annotation.Configuration;

class AppNoticePropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(BindingConfiguration.class);

    @Test
    void 두_플랫폼의_최소_버전과_약관이_바뀌는_날을_두면_앱_안내에_저마다_담긴다() {
        runner.withPropertyValues(
            "app-notice.ios-minimum-version=1.0.1",
            "app-notice.android-minimum-version=1.0.0",
            "app-notice.terms-changes-on=2027-03-01"
        )
            .run(context -> {
                var appNotice = context.getBean(AppNoticeProperties.class).toAppNotice();

                assertThat(appNotice.iosMinimumVersion()).isEqualTo("1.0.1");
                assertThat(appNotice.androidMinimumVersion()).isEqualTo("1.0.0");
                assertThat(appNotice.termsChangesOn()).isEqualTo(LocalDate.of(2027, 3, 1));
            });
    }

    @Test
    void 값이_비어_있거나_공백뿐이면_앱_안내에_없다() {
        // withPropertyValues는 값의 앞뒤 공백을 지워 공백뿐인 값을 넣지 못한다.
        var blanks = TestPropertyValues.of(
            Map.of(
                "app-notice.ios-minimum-version",
                " ",
                "app-notice.android-minimum-version",
                " ",
                "app-notice.terms-changes-on",
                " "
            )
        );

        runner.withInitializer(blanks::applyTo)
            .run(
                context -> assertThat(context.getBean(AppNoticeProperties.class).toAppNotice())
                    .hasAllNullFieldsOrProperties()
            );
    }

    @Test
    void 약관이_바뀌는_날을_연월일이_아닌_지역의_짧은_형식으로_적으면_시작하지_못한다() {
        var shortDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).format(LocalDate.of(2027, 3, 1));

        runner.withPropertyValues("app-notice.terms-changes-on=" + shortDate)
            .run(context -> assertThat(context).hasFailed());
    }

    @Configuration
    @EnableConfigurationProperties(AppNoticeProperties.class)
    static class BindingConfiguration {

    }

}
