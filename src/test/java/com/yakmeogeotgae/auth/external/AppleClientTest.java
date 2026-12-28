package com.yakmeogeotgae.auth.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.FakeAppleServer;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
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
import org.junit.jupiter.params.provider.NullSource;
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

    @Test
    void 앱_ID_목록_중_하나가_대상이고_nonce의_해시가_같은_ID_토큰이면_소셜_식별자를_돌려준다() {
        AppleClient client = new AppleClient(
            apple.clientProperties(List.of("com.yakmeogeotgae.ios", "com.yakmeogeotgae.android"), Duration.ofSeconds(3))
        );
        String idToken = apple.idToken(builder -> builder.audience().single("com.yakmeogeotgae.android"));

        assertThat(client.verify(idToken, FakeAppleServer.NONCE))
            .isEqualTo("001234.abcdef0123456789abcdef0123456789.0001");
    }

    @Test
    void 받아_둔_공개_키로_서명한_ID_토큰은_Apple에_다시_묻지_않고_확인한다() {
        AppleClient client = client(Duration.ofSeconds(3));
        client.verify(apple.idToken("001234.apple-member.0001"), FakeAppleServer.NONCE);

        String socialId = client.verify(apple.idToken("001234.apple-member.0002"), FakeAppleServer.NONCE);

        assertThat(socialId).isEqualTo("001234.apple-member.0002");
        assertThat(apple.requests(FakeAppleServer.PATH)).hasSize(1);
    }

    @Test
    void 받아_둔_목록에_없는_키로_서명한_ID_토큰이_오면_목록을_다시_받아_확인한다() {
        AppleClient client = client(Duration.ofSeconds(3));
        client.verify(apple.idToken("001234.apple-member.0001"), FakeAppleServer.NONCE);
        KeyPair newKey = otherKey();
        apple.respond(200, FakeAppleServer.keySet(newKey, "apple-key-2"));
        String idToken = FakeAppleServer.defaults()
            .header()
            .keyId("apple-key-2")
            .and()
            .subject("001234.apple-member.0002")
            .signWith(newKey.getPrivate())
            .compact();

        assertThat(client.verify(idToken, FakeAppleServer.NONCE)).isEqualTo("001234.apple-member.0002");
    }

    @Test
    void 목록을_다시_받지_못하면_모르는_키는_소셜_로그인을_쓸_수_없다고_거절하고_받아_둔_키는_계속_받는다() {
        AppleClient client = client(Duration.ofSeconds(3));
        client.verify(apple.idToken("001234.apple-member.0001"), FakeAppleServer.NONCE);
        apple.respond(500, "{}");
        String unknownKeyToken = apple.idToken(builder -> builder.header().keyId("unknown").and());

        assertThatThrownBy(() -> client.verify(unknownKeyToken, FakeAppleServer.NONCE))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AUTH_PROVIDER_UNAVAILABLE)
            );

        assertThat(client.verify(apple.idToken("001234.apple-member.0002"), FakeAppleServer.NONCE))
            .isEqualTo("001234.apple-member.0002");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void nonce가_없거나_공백뿐이면_Apple을_부르지_않고_nonce가_필요하다고_거절한다(String nonce) {
        String idToken = apple.idToken("001234.apple-member.0001");

        assertThatThrownBy(() -> client(Duration.ofSeconds(3)).verify(idToken, nonce))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
                assertThat(e.getErrors()).containsExactly(new FieldViolation("nonce", "Apple 로그인에는 nonce가 필요합니다."));
            });
        assertThat(apple.requests(FakeAppleServer.PATH)).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "다른 nonce다, " + FakeAppleServer.NONCE_HASH + ", apple-nonce-2",
        "해시를 그대로 보냈다, " + FakeAppleServer.NONCE_HASH + ", " + FakeAppleServer.NONCE_HASH,
        "ID 토큰에 nonce가 없다, , " + FakeAppleServer.NONCE
    })
    void nonce의_해시가_ID_토큰의_nonce와_다르면_로그인이_필요하다고_거절하고_예외에_nonce가_없다(
        String situation,
        String nonceInToken,
        String nonce
    ) {
        String idToken = apple.idToken(builder -> builder.claim("nonce", nonceInToken));

        assertThatThrownBy(() -> client(Duration.ofSeconds(3)).verify(idToken, nonce))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED);
                assertThat(messagesOf(e)).doesNotContain(nonce);
            });
    }

    @ParameterizedTest
    @MethodSource("unverifiableTokens")
    void 확인하지_못하는_ID_토큰은_로그인이_필요하다고_거절하고_예외에_토큰이_없다(Function<FakeAppleServer, String> token) {
        String idToken = token.apply(apple);

        assertThatThrownBy(() -> client(Duration.ofSeconds(3)).verify(idToken, FakeAppleServer.NONCE))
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

    @ParameterizedTest(name = "만료까지 {0}초: {1}")
    @CsvSource({"30, 001234.abcdef0123456789abcdef0123456789.0001", "-1, DEFAULT_UNAUTHENTICATED"})
    void ID_토큰은_만료_전에만_받는다(long secondsLeft, String expected) {
        String idToken = apple
            .idToken(builder -> builder.expiration(Date.from(Instant.now().plusSeconds(secondsLeft))));

        String result;
        try {
            result = client(Duration.ofSeconds(3)).verify(idToken, FakeAppleServer.NONCE);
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
        assertThatThrownBy(() -> client(timeout).verify(idToken, FakeAppleServer.NONCE))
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

    /** 전역 예외 처리기가 원인까지 로그에 남겨서, 원인의 메시지까지 이어 붙인다. */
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
