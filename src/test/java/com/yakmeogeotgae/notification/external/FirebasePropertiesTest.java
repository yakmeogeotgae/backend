package com.yakmeogeotgae.notification.external;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.notification.FakeFcmServer;
import com.yakmeogeotgae.shared.Covers;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class FirebasePropertiesTest {

    private static final String TOKEN_URI = "https://oauth2.googleapis.com/token";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(BindingConfiguration.class);

    @Covers("194:AC-14")
    @Test
    void 서비스_계정_키가_없으면_시작하지_못한다() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Covers("194:AC-14")
    @ParameterizedTest
    @MethodSource("unreadableCredentials")
    void 서비스_계정_키로_읽지_못하면_시작하지_못하고_오류에_키가_없다(String unreadable) {
        runner.withPropertyValues("firebase.credentials=" + unreadable)
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(messagesOf(context.getStartupFailure()))
                    .contains("FIREBASE_CREDENTIALS")
                    .doesNotContain("not-a-key", FakeFcmServer.PRIVATE_KEY);
            });
    }

    static Stream<Named<String>> unreadableCredentials() {
        String readable = FakeFcmServer.credentials(FakeFcmServer.PRIVATE_KEY, TOKEN_URI);

        return Stream.of(
            Named.of("비었다", " "),
            Named.of("JSON이 아니다", "not-a-key"),
            Named.of("개인 키를 읽지 못한다", FakeFcmServer.credentials("not-a-key", TOKEN_URI)),
            Named.of("서비스 계정이 아니다", readable.replace("service_account", "authorized_user")),
            // 프로젝트가 없으면 보낼 주소를 만들지 못한다.
            Named.of("프로젝트가 없다", readable.replace("project_id", "other_id"))
        );
    }

    private static String messagesOf(Throwable e) {
        return Stream.iterate(e, current -> current != null, Throwable::getCause)
            .map(String::valueOf)
            .reduce("", (left, right) -> left + "\n" + right);
    }

    @Configuration
    @EnableConfigurationProperties(FirebaseProperties.class)
    static class BindingConfiguration {

    }

}
