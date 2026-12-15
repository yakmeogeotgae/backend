package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.dto.result.AccessTokenSubject;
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
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class TokenVerifierTest {

    private static final String SECRET = "test-only-secret-for-signing-tokens-0123456789";
    private static final Instant ISSUED_AT = Instant.parse("2026-12-02T00:00:00Z");
    private static final Instant EXPIRES_AT = ISSUED_AT.plus(Duration.ofHours(1));
    private static final String OTHER_SECRET = "other-secret-for-signing-tokens-0123456789-abc";
    private static final JwtProperties PROPERTIES = new JwtProperties(SECRET);

    private final TokenIssuer tokenIssuer = new TokenIssuer(PROPERTIES, clockAt(ISSUED_AT));

    @Covers({"16:AC-1", "16:AC-5"})
    @ParameterizedTest(name = "만료 시각에서 {0}초: {1}")
    @CsvSource({"-1, 7", "0, DEFAULT_UNAUTHENTICATED", "1, DEFAULT_UNAUTHENTICATED"})
    void 액세스_토큰은_만료_시각_전에만_받아_회원_ID를_돌려준다(long secondsFromExpiry, String expected) {
        String token = tokenIssuer.issueAccessToken(7L, 11L);
        TokenVerifier verifier = verifierAt(EXPIRES_AT.plusSeconds(secondsFromExpiry));

        assertThat(resultOf(() -> verifier.verifyAccessToken(token).memberId())).isEqualTo(expected);
    }

    @Covers("193:AC-1")
    @Test
    void 액세스_토큰이면_토큰이_나온_로그인의_ID를_회원의_ID와_함께_돌려준다() {
        String token = tokenIssuer.issueAccessToken(7L, 11L);

        assertThat(verifierAt(ISSUED_AT).verifyAccessToken(token)).isEqualTo(AccessTokenSubject.of(7L, 11L));
    }

    @Covers({"16:AC-6", "17:AC-4", "17:AC-14"})
    @Test
    void 토큰은_액세스와_리프레시의_종류를_바꿔_쓰지_못한다() {
        String accessToken = tokenIssuer.issueAccessToken(7L, 11L);
        String refreshToken = tokenIssuer.issueRefreshToken(7L);

        assertUnauthenticated(() -> verifierAt(ISSUED_AT).verifyAccessToken(refreshToken), refreshToken);
        assertUnauthenticated(() -> verifierAt(ISSUED_AT).verifyRefreshToken(accessToken), accessToken);
    }

    @Covers({"17:AC-1", "17:AC-5"})
    @Test
    void 서버가_발급한_리프레시_토큰이면_그_회원의_ID를_돌려준다() {
        String token = tokenIssuer.issueRefreshToken(7L);

        assertThat(verifierAt(ISSUED_AT).verifyRefreshToken(token)).isEqualTo(7L);
    }

    @Covers({"16:AC-4", "16:AC-9", "193:AC-12"})
    @ParameterizedTest(name = "{0}")
    @MethodSource("유효하지_않은_토큰")
    void 서명이_다르거나_없거나_만료_시각이_없거나_회원이나_로그인의_ID가_숫자가_아닌_토큰은_거절한다(String 사유, String token) {
        assertUnauthenticated(() -> verifierAt(ISSUED_AT).verifyAccessToken(token), token);
    }

    private static Stream<Arguments> 유효하지_않은_토큰() {
        return Stream.of(
            Arguments.of(
                "다른 비밀 값으로 서명한 토큰",
                accessTokenBuilder("7").signWith(Keys.hmacShaKeyFor(OTHER_SECRET.getBytes(StandardCharsets.UTF_8)))
                    .compact()
            ),
            Arguments.of(
                "만료 시각이 없는 토큰",
                Jwts.builder()
                    .subject("7")
                    .claim("type", "access")
                    .claim("rid", "11")
                    .signWith(PROPERTIES.signingKey())
                    .compact()
            ),
            Arguments.of("서명이 없는 토큰", accessTokenBuilder("7").compact()),
            Arguments.of(
                "회원 ID가 숫자가 아닌 토큰",
                accessTokenBuilder("seven").signWith(PROPERTIES.signingKey()).compact()
            ),
            Arguments.of(
                "로그인 ID가 숫자가 아닌 토큰",
                accessTokenBuilder("7").claim("rid", "eleven").signWith(PROPERTIES.signingKey()).compact()
            )
        );
    }

    private static JwtBuilder accessTokenBuilder(String subject) {
        return Jwts.builder()
            .subject(subject)
            .claim("type", "access")
            .claim("rid", "11")
            .issuedAt(Date.from(ISSUED_AT))
            .expiration(Date.from(EXPIRES_AT));
    }

    private String resultOf(Supplier<Long> verify) {
        try {
            return String.valueOf(verify.get());
        } catch (CustomException e) {
            return e.getErrorCode().name();
        }
    }

    private void assertUnauthenticated(ThrowingCallable verify, String token) {
        assertThatThrownBy(verify)
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED);
                assertThat(e.getMessage()).doesNotContain(token);
                assertThat(e.getCause()).isNull();
            });
    }

    private TokenVerifier verifierAt(Instant now) {
        return new TokenVerifier(PROPERTIES, clockAt(now));
    }

    private static Clock clockAt(Instant now) {
        return Clock.fixed(now, ZoneId.of("Asia/Seoul"));
    }

}
