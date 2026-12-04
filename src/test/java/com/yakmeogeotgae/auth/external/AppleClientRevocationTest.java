package com.yakmeogeotgae.auth.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.FakeAppleServer;
import com.yakmeogeotgae.auth.FakeAppleServer.Request;
import com.yakmeogeotgae.auth.implement.AppleIdentity;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 탈퇴할 때 Apple 토큰을 해지하는 HTTP 약속이다. 가입과 로그인의 ID 토큰 확인은 {@link AppleClientTest}에 있다. */
class AppleClientRevocationTest {

    private static final String AUTHORIZATION_CODE = "c1a2b3d4e5f6.0.abcd.authorization-code";
    private static final long SIX_MONTHS_SECONDS = 15_777_000;

    private FakeAppleServer apple;

    @BeforeEach
    void startApple() {
        apple = new FakeAppleServer();
    }

    @AfterEach
    void stopApple() {
        apple.close();
    }

    @Covers("68:AC-1")
    @ParameterizedTest
    @ValueSource(strings = {"com.yakmeogeotgae.ios", "com.yakmeogeotgae.android"})
    void ID_토큰의_Apple_회원_ID와_그_토큰을_받은_앱_ID를_돌려준다(String clientId) {
        String idToken = apple
            .idToken(builder -> builder.subject("001234.apple-member.0001").audience().single(clientId));

        AppleIdentity identity = client(Duration.ofSeconds(3)).identify(idToken);

        assertThat(identity.appleMemberId()).isEqualTo("001234.apple-member.0001");
        assertThat(identity.clientId()).isEqualTo(clientId);
    }

    @Covers({"68:AC-4", "68:AC-8"})
    @Test
    void 확인하지_못하는_ID_토큰은_로그인이_필요하다고_거절하고_예외에_토큰이_없다() {
        String idToken = apple.idToken(builder -> builder.issuer("https://evil.example.com"));

        assertThatThrownBy(() -> client(Duration.ofSeconds(3)).identify(idToken))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED);
                assertThat(messagesOf(e)).doesNotContain(idToken);
            });
    }

    @Covers("68:AC-1")
    @ParameterizedTest
    @ValueSource(strings = {"com.yakmeogeotgae.ios", "com.yakmeogeotgae.android"})
    void 인가_코드를_그_앱_ID로_Apple_토큰과_바꾼다(String clientId) {
        client(Duration.ofSeconds(3)).revoke(clientId, AUTHORIZATION_CODE);

        Request exchange = single(FakeAppleServer.TOKEN_PATH);
        assertThat(exchange.method()).isEqualTo("POST");
        assertThat(exchange.contentType()).startsWith("application/x-www-form-urlencoded");
        assertThat(exchange.form()).containsEntry("client_id", clientId)
            .containsEntry("code", AUTHORIZATION_CODE)
            .containsEntry("grant_type", "authorization_code")
            .containsKey("client_secret");
    }

    @Covers("68:AC-1")
    @ParameterizedTest
    @ValueSource(strings = {"com.yakmeogeotgae.ios", "com.yakmeogeotgae.android"})
    void 교환으로_받은_Apple_리프레시_토큰을_그_앱_ID로_해지한다(String clientId) {
        client(Duration.ofSeconds(3)).revoke(clientId, AUTHORIZATION_CODE);

        Request revocation = single(FakeAppleServer.REVOKE_PATH);
        assertThat(revocation.method()).isEqualTo("POST");
        assertThat(revocation.contentType()).startsWith("application/x-www-form-urlencoded");
        assertThat(revocation.form()).containsEntry("client_id", clientId)
            .containsEntry("token", FakeAppleServer.APPLE_REFRESH_TOKEN)
            .containsEntry("token_type_hint", "refresh_token")
            .containsKey("client_secret");
    }

    @Covers("68:AC-2")
    @Test
    void 교환과_해지의_클라이언트_시크릿은_Apple의_키로_서명한_JWT다() {
        String clientId = "com.yakmeogeotgae.android";

        client(Duration.ofSeconds(3)).revoke(clientId, AUTHORIZATION_CODE);

        for (String path : List.of(FakeAppleServer.TOKEN_PATH, FakeAppleServer.REVOKE_PATH)) {
            Jws<Claims> secret = parseClientSecret(single(path).form().get("client_secret"));
            Claims claims = secret.getPayload();
            assertThat(secret.getHeader().getAlgorithm()).isEqualTo("ES256");
            assertThat(secret.getHeader().getKeyId()).isEqualTo(FakeAppleServer.CLIENT_SECRET_KEY_ID);
            assertThat(claims.getIssuer()).isEqualTo(FakeAppleServer.TEAM_ID);
            assertThat(claims.getSubject()).isEqualTo(clientId);
            assertThat(claims.getAudience()).containsExactly("https://appleid.apple.com");
            assertThat(claims.getIssuedAt()).isNotNull();
            assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
            assertThat(
                claims.getExpiration().toInstant().getEpochSecond() - claims.getIssuedAt().toInstant().getEpochSecond()
            )
                .isLessThanOrEqualTo(SIX_MONTHS_SECONDS);
        }
    }

    @Covers({"68:AC-4", "68:AC-8"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "400|{\"error\":\"invalid_grant\"}|DEFAULT_UNAUTHENTICATED",
        "401|{\"error\":\"invalid_client\"}|DEFAULT_UNAUTHENTICATED",
        "500|{}|AUTH_PROVIDER_UNAVAILABLE",
        "503|{}|AUTH_PROVIDER_UNAVAILABLE",
        "200|not json|AUTH_PROVIDER_UNAVAILABLE",
        "200|{}|AUTH_PROVIDER_UNAVAILABLE",
        "200|{\"access_token\":\"apple-access-token-1\",\"refresh_token\":\"\"}|AUTH_PROVIDER_UNAVAILABLE"
    })
    void 교환이_실패하면_해지를_요청하지_않고_예외에_값이_없다(int status, String body, ErrorCode expected) {
        apple.respond(FakeAppleServer.TOKEN_PATH, status, body);

        assertRevokeFails(expected, Duration.ofSeconds(3));
        assertThat(apple.requests(FakeAppleServer.REVOKE_PATH)).isEmpty();
    }

    @Covers("68:AC-4")
    @Test
    void 교환이_제한_시간_안에_답하지_않으면_해지를_요청하지_않는다() {
        apple.hang(FakeAppleServer.TOKEN_PATH);

        assertRevokeFails(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, Duration.ofMillis(300));
        assertThat(apple.requests(FakeAppleServer.REVOKE_PATH)).isEmpty();
    }

    @Covers("68:AC-4")
    @Test
    void 교환에_연결하지_못하면_실패한다() {
        apple.close();

        assertRevokeFails(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, Duration.ofSeconds(3));
    }

    @Covers({"68:AC-4", "68:AC-8"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "400|{\"error\":\"invalid_request\"}|DEFAULT_UNAUTHENTICATED",
        "500|{}|AUTH_PROVIDER_UNAVAILABLE"
    })
    void 해지가_오류로_답하면_실패하고_예외에_값이_없다(int status, String body, ErrorCode expected) {
        apple.respond(FakeAppleServer.REVOKE_PATH, status, body);

        assertRevokeFails(expected, Duration.ofSeconds(3));
    }

    @Covers("68:AC-4")
    @Test
    void 해지가_제한_시간_안에_답하지_않으면_실패한다() {
        apple.hang(FakeAppleServer.REVOKE_PATH);

        assertRevokeFails(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, Duration.ofMillis(300));
    }

    @Covers("68:AC-4")
    @Test
    void 해지의_연결이_끊기면_실패한다() {
        apple.disconnect(FakeAppleServer.REVOKE_PATH);

        assertRevokeFails(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, Duration.ofSeconds(3));
    }

    /** 해지가 실패하고, 예외에 인가 코드, Apple의 토큰, 클라이언트 시크릿이 없다. */
    private void assertRevokeFails(ErrorCode expected, Duration timeout) {
        assertThatThrownBy(() -> client(timeout).revoke(FakeAppleServer.CLIENT_ID, AUTHORIZATION_CODE))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(expected);
                String messages = messagesOf(e);
                assertThat(messages).doesNotContain(AUTHORIZATION_CODE, FakeAppleServer.APPLE_REFRESH_TOKEN);
                for (String path : List.of(FakeAppleServer.TOKEN_PATH, FakeAppleServer.REVOKE_PATH)) {
                    apple.requests(path)
                        .stream()
                        .map(Request::form)
                        .map(form -> form.get("client_secret"))
                        .forEach(secret -> assertThat(messages).doesNotContain(secret));
                }
            });
    }

    private Request single(String path) {
        List<Request> requests = apple.requests(path);
        assertThat(requests).hasSize(1);
        return requests.getFirst();
    }

    private AppleClient client(Duration timeout) {
        return new AppleClient(
            apple.clientProperties(
                List.of("com.yakmeogeotgae.ios", "com.yakmeogeotgae.android", FakeAppleServer.CLIENT_ID),
                timeout
            )
        );
    }

    private static Jws<Claims> parseClientSecret(String clientSecret) {
        return Jwts.parser()
            .verifyWith(FakeAppleServer.clientSecretPublicKey())
            .build()
            .parseSignedClaims(clientSecret);
    }

    private static String messagesOf(Throwable e) {
        StringBuilder messages = new StringBuilder();
        for (Throwable current = e; current != null; current = current.getCause()) {
            messages.append(current.getMessage()).append('\n');
        }
        return messages.toString();
    }

}
