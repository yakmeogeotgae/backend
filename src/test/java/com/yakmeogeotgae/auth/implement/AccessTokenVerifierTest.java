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
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class AccessTokenVerifierTest {

    private static final String SECRET = "test-only-secret-for-signing-tokens-0123456789";
    private static final Instant ISSUED_AT = Instant.parse("2026-12-02T00:00:00Z");
    private static final Instant EXPIRES_AT = ISSUED_AT.plus(Duration.ofHours(1));
    private static final JwtProperties PROPERTIES = new JwtProperties(SECRET);

    private final TokenIssuer tokenIssuer = new TokenIssuer(PROPERTIES, clockAt(ISSUED_AT));

    @Covers("16:AC-1")
    @Test
    void 서버가_발급한_액세스_토큰이면_그_회원의_ID를_돌려준다() {
        String token = tokenIssuer.issueAccessToken(7L, 11L);

        assertThat(verifierAt(ISSUED_AT).verify(token)).isEqualTo(7L);
    }

    @Covers("38:AC-4")
    @Test
    void 이름을_바꾸기_전에_발급한_did_클레임의_액세스_토큰도_만료_전이면_그_회원의_ID를_돌려준다() {
        String token = accessTokenBuilder("7").claim("did", "11").signWith(PROPERTIES.signingKey()).compact();

        assertThat(verifierAt(ISSUED_AT).verify(token)).isEqualTo(7L);
    }

    @Covers("16:AC-5")
    @Test
    void 만료_시각_직전까지는_받는다() {
        String token = tokenIssuer.issueAccessToken(7L, 11L);

        assertThat(verifierAt(EXPIRES_AT.minusSeconds(1)).verify(token)).isEqualTo(7L);
    }

    @Covers("16:AC-5")
    @Test
    void 만료_시각_정각부터는_거절한다() {
        String token = tokenIssuer.issueAccessToken(7L, 11L);

        assertUnauthenticated(() -> verifierAt(EXPIRES_AT).verify(token), token);
    }

    @Covers("16:AC-5")
    @Test
    void 만료_시각_직후에는_거절한다() {
        String token = tokenIssuer.issueAccessToken(7L, 11L);

        assertUnauthenticated(() -> verifierAt(EXPIRES_AT.plusSeconds(1)).verify(token), token);
    }

    @Covers("16:AC-6")
    @Test
    void 리프레시_토큰은_액세스_토큰_대신_쓰지_못한다() {
        String refreshToken = tokenIssuer.issueRefreshToken(7L);

        assertUnauthenticated(() -> verifierAt(ISSUED_AT).verify(refreshToken), refreshToken);
    }

    @Covers({"16:AC-4", "16:AC-9"})
    @ParameterizedTest(name = "{0}")
    @MethodSource("유효하지_않은_토큰")
    void 서명이_다르거나_JWT가_아니거나_서명이_없거나_만료_시각이_없거나_회원_ID가_잘못된_토큰은_거절한다(String 사유, String token) {
        assertUnauthenticated(() -> verifierAt(ISSUED_AT).verify(token), token);
    }

    private static Stream<Arguments> 유효하지_않은_토큰() {
        String otherSecret = "other-secret-for-signing-tokens-0123456789-abc";

        return Stream.of(
            Arguments.of(
                "다른 비밀 값으로 서명한 토큰",
                accessTokenBuilder("7").signWith(Keys.hmacShaKeyFor(otherSecret.getBytes(StandardCharsets.UTF_8)))
                    .compact()
            ),
            Arguments.of("JWT 형식이 아닌 문자열", "not-a-jwt"),
            Arguments.of(
                "만료 시각이 없는 토큰",
                Jwts.builder()
                    .subject("7")
                    .claim("type", "access")
                    .signWith(PROPERTIES.signingKey())
                    .compact()
            ),
            Arguments.of("서명이 없는 토큰", accessTokenBuilder("7").compact()),
            Arguments.of(
                "회원 ID가 없는 토큰",
                accessTokenBuilder(null).signWith(PROPERTIES.signingKey()).compact()
            ),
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
            .issuedAt(Date.from(ISSUED_AT))
            .expiration(Date.from(EXPIRES_AT));
    }

    private void assertUnauthenticated(ThrowingCallable verify, String token) {
        assertThatThrownBy(verify)
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED);
                // 거절의 사유에 토큰 원문이 새지 않아야 한다 (16:AC-9).
                assertThat(e.getMessage()).doesNotContain(token);
                assertThat(e.getCause()).isNull();
            });
    }

    private AccessTokenVerifier verifierAt(Instant now) {
        return new AccessTokenVerifier(PROPERTIES, clockAt(now));
    }

    private static Clock clockAt(Instant now) {
        return Clock.fixed(now, ZoneId.of("Asia/Seoul"));
    }

}
