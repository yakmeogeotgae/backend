package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TokenVerifierTest {

    private static final String SECRET = "test-only-secret-for-signing-tokens-0123456789";
    private static final String OTHER_SECRET = "other-secret-for-signing-tokens-0123456789-abc";
    private static final JwtProperties PROPERTIES = new JwtProperties(SECRET);

    private final TokenIssuer tokenIssuer = new TokenIssuer(PROPERTIES);
    private final TokenVerifier tokenVerifier = new TokenVerifier(PROPERTIES);

    @Covers({"16:AC-1", "212:AC-2"})
    @Test
    void 액세스_토큰은_만료되기_전에만_받아_회원_ID를_돌려준다() {
        var expiresInOneMinute = LocalDateTime.now().minusHours(1).plusMinutes(1);
        var expiredOneMinuteAgo = LocalDateTime.now().minusHours(1).minusMinutes(1);
        var valid = tokenIssuer.issueAccessToken(7L, expiresInOneMinute);
        var expired = tokenIssuer.issueAccessToken(7L, expiredOneMinuteAgo);

        assertThat(tokenVerifier.verify(valid, TokenType.ACCESS)).isEqualTo(7L);
        assertUnauthenticated(() -> tokenVerifier.verify(expired, TokenType.ACCESS), expired);
    }

    @Covers({"17:AC-1", "212:AC-3"})
    @Test
    void 리프레시_토큰은_만료되기_전에만_받아_회원_ID를_돌려준다() {
        var expiresInOneMinute = LocalDateTime.now().minusDays(14).plusMinutes(1);
        var expiredOneMinuteAgo = LocalDateTime.now().minusDays(14).minusMinutes(1);
        var valid = tokenIssuer.issueRefreshToken(7L, expiresInOneMinute);
        var expired = tokenIssuer.issueRefreshToken(7L, expiredOneMinuteAgo);

        assertThat(tokenVerifier.verify(valid, TokenType.REFRESH)).isEqualTo(7L);
        assertUnauthenticated(() -> tokenVerifier.verify(expired, TokenType.REFRESH), expired);
    }

    @Covers({"16:AC-6", "17:AC-4", "17:AC-14"})
    @Test
    void 토큰은_액세스와_리프레시의_종류를_바꿔_쓰지_못한다() {
        var accessToken = tokenIssuer.issueAccessToken(7L, LocalDateTime.now());
        var refreshToken = tokenIssuer.issueRefreshToken(7L, LocalDateTime.now());

        assertUnauthenticated(() -> tokenVerifier.verify(refreshToken, TokenType.ACCESS), refreshToken);
        assertUnauthenticated(() -> tokenVerifier.verify(accessToken, TokenType.REFRESH), accessToken);
    }

    @Covers({"16:AC-4", "16:AC-9"})
    @ParameterizedTest(name = "{0}")
    @MethodSource("유효하지_않은_토큰")
    void 서명이_다르거나_없거나_회원_ID가_숫자가_아닌_토큰은_거절한다(String 사유, String token) {
        assertUnauthenticated(() -> tokenVerifier.verify(token, TokenType.ACCESS), token);
    }

    private static Stream<Arguments> 유효하지_않은_토큰() {
        return Stream.of(
            Arguments.of(
                "다른 비밀 값으로 서명한 토큰",
                accessTokenBuilder("7").signWith(Keys.hmacShaKeyFor(OTHER_SECRET.getBytes(StandardCharsets.UTF_8)))
                    .compact()
            ),
            Arguments.of("서명이 없는 토큰", accessTokenBuilder("7").compact()),
            Arguments.of(
                "회원 ID가 숫자가 아닌 토큰",
                accessTokenBuilder("seven").signWith(PROPERTIES.signingKey()).compact()
            )
        );
    }

    private static JwtBuilder accessTokenBuilder(String subject) {
        return Jwts.builder()
            .subject(subject)
            .claim("type", "access")
            .expiration(Date.from(Instant.now().plus(Duration.ofHours(1))));
    }

    private void assertUnauthenticated(ThrowingCallable verify, String token) {
        assertThatThrownBy(verify)
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED);
                assertThat(e.getMessage()).doesNotContain(token);
                assertThat(e.getCause()).isNull();
            });
    }

}
