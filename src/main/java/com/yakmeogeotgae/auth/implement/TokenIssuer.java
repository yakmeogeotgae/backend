package com.yakmeogeotgae.auth.implement;

import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

/** 서버가 발급하는 액세스 토큰(1시간)과 리프레시 토큰(14일). ADR-0006. */
@Component
public class TokenIssuer {

    private static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofHours(1);
    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(14);
    private static final String TYPE = "type";
    private static final String DEVICE_LOGIN_ID = "did";

    private final SecretKey key;
    private final Clock clock;

    public TokenIssuer(JwtProperties properties, Clock clock) {
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        this.clock = clock;
    }

    public String issueAccessToken(Long memberId, Long deviceLoginId) {
        return builder(memberId, ACCESS_TOKEN_LIFETIME, "access")
            .claim(DEVICE_LOGIN_ID, deviceLoginId.toString())
            .compact();
    }

    public String issueRefreshToken(Long memberId) {
        // 같은 회원에게 같은 시각에 발급해도 토큰이 겹치지 않게 고유 값을 담는다.
        return builder(memberId, REFRESH_TOKEN_LIFETIME, "refresh")
            .id(UUID.randomUUID().toString())
            .compact();
    }

    private JwtBuilder builder(Long memberId, Duration lifetime, String type) {
        Instant now = clock.instant();

        return Jwts.builder()
            .subject(memberId.toString())
            .claim(TYPE, type)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(lifetime)))
            .signWith(key, Jwts.SIG.HS256);
    }

}
