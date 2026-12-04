package com.yakmeogeotgae.auth.external;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeAppleServer;
import com.yakmeogeotgae.shared.Covers;
import io.jsonwebtoken.Jwts;
import java.security.interfaces.RSAPrivateKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class ApplePropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(BindingConfiguration.class);

    @Covers("68:AC-9")
    @ParameterizedTest
    @ValueSource(strings = {
        "apple.team-id",
        "apple.key-id",
        "apple.private-key"
    })
    void 해지에_쓸_설정이_없으면_시작하지_못한다(String missing) {
        runner.withPropertyValues(validPropertiesWithout(missing))
            .run(context -> assertThat(context).hasFailed());
    }

    @Covers("68:AC-9")
    @ParameterizedTest
    @ValueSource(strings = {
        "apple.team-id= ",
        "apple.key-id= ",
        "apple.private-key= "
    })
    void 해지에_쓸_설정이_비면_시작하지_못한다(String blank) {
        runner.withPropertyValues(FakeAppleServer.REQUIRED_PROPERTIES)
            .withPropertyValues(blank)
            .run(context -> assertThat(context).hasFailed());
    }

    @Covers("68:AC-9")
    @ParameterizedTest
    @MethodSource("unreadableKeys")
    void 개인_키를_P256_EC_개인_키로_읽지_못하면_시작하지_못하고_오류에_키가_없다(String unreadable) {
        runner.withPropertyValues(FakeAppleServer.REQUIRED_PROPERTIES)
            .withPropertyValues("apple.private-key=" + unreadable)
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(messagesOf(context.getStartupFailure())).doesNotContain(unreadable);
            });
    }

    static Stream<Named<String>> unreadableKeys() {
        RSAPrivateKey rsaKey = (RSAPrivateKey) Jwts.SIG.RS256.keyPair().build().getPrivate();
        byte[] p384Key = Jwts.SIG.ES384.keyPair().build().getPrivate().getEncoded();
        return Stream.of(
            Named.of("Base64가 아니다", "not-a-key"),
            Named.of("Base64지만 키가 아니다", "bm90LWEta2V5"),
            Named.of("RSA 개인 키다", Base64.getEncoder().encodeToString(rsaKey.getEncoded())),
            // ES256은 P-256 키로만 서명한다.
            Named.of("P-256이 아닌 EC 개인 키다", Base64.getEncoder().encodeToString(p384Key))
        );
    }

    @Covers("68:AC-10")
    @Test
    void p8_파일의_내용을_그대로_받은_개인_키를_읽는다() {
        AppleProperties properties = FakeAppleServer
            .properties(FakeAppleServer.p8File(FakeAppleServer.CLIENT_SECRET_KEY));

        assertThat(properties.signingKey()).isEqualTo(FakeAppleServer.properties().signingKey());
    }

    @Covers("68:AC-10")
    @Test
    void 줄바꿈이_없는_p8_파일의_내용도_개인_키로_읽는다() {
        String oneLine = FakeAppleServer.p8File(FakeAppleServer.CLIENT_SECRET_KEY).replace("\n", "");

        AppleProperties properties = FakeAppleServer.properties(oneLine);

        assertThat(properties.signingKey()).isEqualTo(FakeAppleServer.properties().signingKey());
    }

    private static String[] validPropertiesWithout(String missing) {
        return Arrays.stream(FakeAppleServer.REQUIRED_PROPERTIES)
            .filter(property -> !property.startsWith(missing + "="))
            .toArray(String[]::new);
    }

    private static String messagesOf(Throwable e) {
        return Stream.iterate(e, current -> current != null, Throwable::getCause)
            .map(String::valueOf)
            .reduce("", (left, right) -> left + "\n" + right);
    }

    @Configuration
    @EnableConfigurationProperties(AppleProperties.class)
    static class BindingConfiguration {

    }

}
