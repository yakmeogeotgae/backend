package com.yakmeogeotgae.auth.implement;

import io.jsonwebtoken.Jwts;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

@Component
public class TokenIssuer {

    private static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofHours(1);
    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(14);
    static final String TYPE = "type";

    private final SecretKey key;

    public TokenIssuer(JwtProperties properties) {
        this.key = properties.signingKey();
    }

    public String issueAccessToken(Long memberId, LocalDateTime now) {
        return Jwts.builder()
            .subject(memberId.toString())
            .claim(TYPE, TokenType.ACCESS.getClaim())
            .issuedAt(toDate(now))
            .expiration(toDate(now.plus(ACCESS_TOKEN_LIFETIME)))
            .signWith(key, Jwts.SIG.HS256)
            .compact();
    }

    public String issueRefreshToken(Long memberId, LocalDateTime now) {
        // 같은 회원에게 같은 시각에 발급해도 토큰이 겹치지 않게 고유 값을 담는다.
        return Jwts.builder()
            .id(UUID.randomUUID().toString())
            .subject(memberId.toString())
            .claim(TYPE, TokenType.REFRESH.getClaim())
            .issuedAt(toDate(now))
            .expiration(toDate(now.plus(REFRESH_TOKEN_LIFETIME)))
            .signWith(key, Jwts.SIG.HS256)
            .compact();
    }

    private Date toDate(LocalDateTime time) {
        return Date.from(time.atZone(ZoneId.systemDefault()).toInstant());
    }

}
