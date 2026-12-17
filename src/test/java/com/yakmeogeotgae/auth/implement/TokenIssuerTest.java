package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TokenIssuerTest {

    private static final String SECRET = "test-only-secret-for-signing-tokens-0123456789";
    private static final LocalDateTime ISSUED_AT = LocalDateTime.of(2026, 12, 2, 9, 0);
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    private final TokenIssuer tokenIssuer = new TokenIssuer(new JwtProperties(SECRET));

    @Covers({"15:AC-16", "212:AC-1"})
    @Test
    void 액세스_토큰은_서버의_HS256_서명이고_회원_ID와_종류와_발급_시각과_만료_시각만_담는다() {
        String token = tokenIssuer.issueAccessToken(7L, ISSUED_AT);

        Jws<Claims> parsed = parseAt(token, ISSUED_AT);
        assertThat(parsed.getHeader().getAlgorithm()).isEqualTo("HS256");
        assertThat(parsed.getPayload().getSubject()).isEqualTo("7");
        assertThat(parsed.getPayload().get("type", String.class)).isEqualTo("access");
        assertThat(parsed.getPayload()).containsOnlyKeys("sub", "type", "iat", "exp");
    }

    @Covers({"15:AC-16", "15:AC-17"})
    @ParameterizedTest
    @CsvSource({"access, PT1H", "refresh, P14D"})
    void 토큰은_종류마다_정한_기간이_지나기_직전까지_쓰고_직후에는_만료된다(String type, Duration lifetime) {
        String token = "access".equals(type)
            ? tokenIssuer.issueAccessToken(7L, ISSUED_AT)
            : tokenIssuer.issueRefreshToken(7L, ISSUED_AT);

        assertThatCode(() -> parseAt(token, ISSUED_AT.plus(lifetime).minusSeconds(1))).doesNotThrowAnyException();
        assertThatThrownBy(() -> parseAt(token, ISSUED_AT.plus(lifetime).plusSeconds(1)))
            .isInstanceOf(ExpiredJwtException.class);
    }

    @Covers("15:AC-17")
    @Test
    void 리프레시_토큰은_서버의_HS256_서명이고_회원_ID를_담는다() {
        String token = tokenIssuer.issueRefreshToken(7L, ISSUED_AT);

        Jws<Claims> parsed = parseAt(token, ISSUED_AT);
        assertThat(parsed.getHeader().getAlgorithm()).isEqualTo("HS256");
        assertThat(parsed.getPayload().getSubject()).isEqualTo("7");
        assertThat(parsed.getPayload().get("type", String.class)).isEqualTo("refresh");
        assertThat(parsed.getPayload()).containsOnlyKeys("jti", "sub", "type", "iat", "exp");
    }

    @Covers("15:AC-17")
    @Test
    void 같은_회원에게_같은_시각에_리프레시_토큰을_두_번_발급해도_서로_다르다() {
        assertThat(tokenIssuer.issueRefreshToken(7L, ISSUED_AT))
            .isNotEqualTo(tokenIssuer.issueRefreshToken(7L, ISSUED_AT));
    }

    private Jws<Claims> parseAt(String token, LocalDateTime now) {
        return Jwts.parser()
            .verifyWith(KEY)
            .clock(() -> Date.from(now.atZone(ZoneId.systemDefault()).toInstant()))
            .build()
            .parseSignedClaims(token);
    }

}
