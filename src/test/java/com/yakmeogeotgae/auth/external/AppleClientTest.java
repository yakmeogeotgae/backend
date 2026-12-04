package com.yakmeogeotgae.auth.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.FakeAppleServer;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class AppleClientTest {

    private FakeAppleServer apple;

    @BeforeEach
    void startApple() {
        apple = new FakeAppleServer();
    }

    @AfterEach
    void stopApple() {
        apple.close();
    }

    @Covers("19:AC-1")
    @Test
    void 앱_ID_목록_중_하나가_대상인_ID_토큰이면_Apple_회원_ID를_돌려준다() {
        AppleClient client = new AppleClient(
            apple.clientProperties(List.of("com.yakmeogeotgae.ios", "com.yakmeogeotgae.android"), Duration.ofSeconds(3))
        );
        String idToken = apple.idToken(builder -> builder.audience().single("com.yakmeogeotgae.android"));

        assertThat(client.verify(idToken)).isEqualTo("001234.abcdef0123456789abcdef0123456789.0001");
    }

    @Covers("19:AC-4")
    @ParameterizedTest
    @MethodSource("unverifiableTokens")
    void 확인하지_못하는_ID_토큰은_로그인이_필요하다고_거절하고_예외에_토큰이_없다(Function<FakeAppleServer, String> token) {
        String idToken = token.apply(apple);

        assertThatThrownBy(() -> client(Duration.ofSeconds(3)).verify(idToken))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED);
                assertThat(messagesOf(e)).doesNotContain(idToken);
            });
    }

    static Stream<Named<Function<FakeAppleServer, String>>> unverifiableTokens() {
        return Stream.of(
            Named.of("JWT가 아니다", apple -> "not-a-jwt"),
            Named.of("다른 키로 서명했다", apple -> FakeAppleServer.defaults().signWith(otherKey().getPrivate()).compact()),
            Named.of("공개 키 목록에 없는 키 ID다", apple -> apple.idToken(builder -> builder.header().keyId("unknown").and())),
            Named.of("서명이 없다", apple -> FakeAppleServer.defaults().compact()),
            Named.of("발급자가 Apple이 아니다", apple -> apple.idToken(builder -> builder.issuer("https://evil.example.com"))),
            Named.of("대상이 이 앱이 아니다", apple -> apple.idToken(builder -> builder.audience().single("com.other.app"))),
            Named.of("sub가 없다", apple -> apple.idToken(builder -> builder.subject(null)))
        );
    }

    @Covers("19:AC-5")
    @ParameterizedTest(name = "만료까지 {0}초: {1}")
    @CsvSource({"30, 001234.abcdef0123456789abcdef0123456789.0001", "-1, DEFAULT_UNAUTHENTICATED"})
    void ID_토큰은_만료_전에만_받는다(long secondsLeft, String expected) {
        String idToken = apple
            .idToken(builder -> builder.expiration(Date.from(Instant.now().plusSeconds(secondsLeft))));

        String result;
        try {
            result = client(Duration.ofSeconds(3)).verify(idToken);
        } catch (CustomException e) {
            result = e.getErrorCode().name();
        }

        assertThat(result).isEqualTo(expected);
    }

    @Covers("19:AC-6")
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "500|{}",
        "200|not json",
        "200|{\"keys\":\"not a list\"}"
    })
    void Apple이_오류로_답하거나_공개_키_목록을_읽지_못하면_소셜_로그인을_쓸_수_없다고_거절한다(int status, String body) {
        String idToken = apple.idToken("001234.apple-member.0001");
        apple.respond(status, body);

        assertRejectedWith(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, idToken, Duration.ofSeconds(3));
    }

    @Covers("19:AC-6")
    @Test
    void Apple이_제한_시간_안에_답하지_않으면_소셜_로그인을_쓸_수_없다고_거절한다() {
        String idToken = apple.idToken("001234.apple-member.0001");
        apple.hang();

        assertRejectedWith(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, idToken, Duration.ofMillis(300));
    }

    @Covers("19:AC-6")
    @Test
    void Apple의_응답_제한_시간은_설정이_없으면_3초다() {
        new ApplicationContextRunner().withUserConfiguration(BindingConfiguration.class)
            .withPropertyValues(FakeAppleServer.REQUIRED_PROPERTIES)
            .run(
                context -> assertThat(context.getBean(AppleProperties.class).timeout()).isEqualTo(Duration.ofSeconds(3))
            );
    }

    @Covers("19:AC-8")
    @ParameterizedTest
    @ValueSource(strings = {"apple.client-ids= , ", "apple.api-base-url=http://localhost"})
    void 앱_ID_목록이_없거나_비면_시작하지_못한다(String property) {
        new ApplicationContextRunner().withUserConfiguration(BindingConfiguration.class)
            .withPropertyValues(requiredPropertiesWithoutClientIds())
            .withPropertyValues(property)
            .run(context -> assertThat(context).hasFailed());
    }

    private void assertRejectedWith(ErrorCode expected, String idToken, Duration timeout) {
        assertThatThrownBy(() -> client(timeout).verify(idToken))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(expected);
                assertThat(messagesOf(e)).doesNotContain(idToken);
            });
    }

    private AppleClient client(Duration timeout) {
        return new AppleClient(apple.clientProperties(List.of(FakeAppleServer.CLIENT_ID), timeout));
    }

    private static String[] requiredPropertiesWithoutClientIds() {
        return Arrays.stream(FakeAppleServer.REQUIRED_PROPERTIES)
            .filter(property -> !property.startsWith("apple.client-ids="))
            .toArray(String[]::new);
    }

    /** 예외와 그 원인들의 메시지를 이어 붙인다. 토큰 원문이 로그에 남는지 확인하는 데 쓴다. */
    private static String messagesOf(Throwable e) {
        StringBuilder messages = new StringBuilder();
        for (Throwable current = e; current != null; current = current.getCause()) {
            messages.append(current.getMessage()).append('\n');
        }
        return messages.toString();
    }

    private static KeyPair otherKey() {
        return Jwts.SIG.RS256.keyPair().build();
    }

    @Configuration
    @EnableConfigurationProperties(AppleProperties.class)
    static class BindingConfiguration {

    }

}
