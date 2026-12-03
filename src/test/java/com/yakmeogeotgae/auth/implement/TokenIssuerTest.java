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
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;

class TokenIssuerTest {

    private static final String SECRET = "test-only-secret-for-signing-tokens-0123456789";
    private static final Instant ISSUED_AT = Instant.parse("2026-12-02T00:00:00Z");
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    private final TokenIssuer tokenIssuer = new TokenIssuer(
        new JwtProperties(SECRET),
        Clock.fixed(ISSUED_AT, ZoneId.of("Asia/Seoul"))
    );

    @Covers({"15:AC-16", "38:AC-3"})
    @Test
    void 액세스_토큰은_서버의_HS256_서명이고_회원_ID와_리프레시_토큰_ID를_담는다() {
        String token = tokenIssuer.issueAccessToken(7L, 11L);

        Jws<Claims> parsed = parseAt(token, ISSUED_AT);
        assertThat(parsed.getHeader().getAlgorithm()).isEqualTo("HS256");
        assertThat(parsed.getPayload().getSubject()).isEqualTo("7");
        assertThat(parsed.getPayload().get("rid", String.class)).isEqualTo("11");
        assertThat(parsed.getPayload().get("did")).isNull();
        assertThat(parsed.getPayload().get("type", String.class)).isEqualTo("access");
    }

    @Covers("15:AC-16")
    @Test
    void 액세스_토큰은_발급한_지_1시간이_지나기_직전까지_쓰고_직후에는_만료된다() {
        String token = tokenIssuer.issueAccessToken(7L, 11L);

        assertThatCode(() -> parseAt(token, ISSUED_AT.plus(Duration.ofHours(1)).minusSeconds(1)))
            .doesNotThrowAnyException();
        assertThatThrownBy(() -> parseAt(token, ISSUED_AT.plus(Duration.ofHours(1)).plusSeconds(1)))
            .isInstanceOf(ExpiredJwtException.class);
    }

    @Covers("15:AC-17")
    @Test
    void 리프레시_토큰은_서버의_HS256_서명이고_회원_ID를_담는다() {
        String token = tokenIssuer.issueRefreshToken(7L);

        Jws<Claims> parsed = parseAt(token, ISSUED_AT);
        assertThat(parsed.getHeader().getAlgorithm()).isEqualTo("HS256");
        assertThat(parsed.getPayload().getSubject()).isEqualTo("7");
        assertThat(parsed.getPayload().get("did")).isNull();
    }

    @Covers("15:AC-17")
    @Test
    void 리프레시_토큰은_발급한_지_14일이_지나기_직전까지_쓰고_직후에는_만료된다() {
        String token = tokenIssuer.issueRefreshToken(7L);

        assertThatCode(() -> parseAt(token, ISSUED_AT.plus(Duration.ofDays(14)).minusSeconds(1)))
            .doesNotThrowAnyException();
        assertThatThrownBy(() -> parseAt(token, ISSUED_AT.plus(Duration.ofDays(14)).plusSeconds(1)))
            .isInstanceOf(ExpiredJwtException.class);
    }

    @Covers("15:AC-17")
    @Test
    void 액세스_토큰과_리프레시_토큰은_종류가_달라_서로_대신_쓰지_못한다() {
        String access = tokenIssuer.issueAccessToken(7L, 11L);
        String refresh = tokenIssuer.issueRefreshToken(7L);

        assertThat(parseAt(access, ISSUED_AT).getPayload().get("type")).isEqualTo("access");
        assertThat(parseAt(refresh, ISSUED_AT).getPayload().get("type")).isEqualTo("refresh");
    }

    @Covers("15:AC-17")
    @Test
    void 같은_회원에게_같은_시각에_리프레시_토큰을_두_번_발급해도_서로_다르다() {
        assertThat(tokenIssuer.issueRefreshToken(7L)).isNotEqualTo(tokenIssuer.issueRefreshToken(7L));
    }

    private Jws<Claims> parseAt(String token, Instant now) {
        return Jwts.parser()
            .verifyWith(KEY)
            .clock(() -> Date.from(now))
            .build()
            .parseSignedClaims(token);
    }

}
