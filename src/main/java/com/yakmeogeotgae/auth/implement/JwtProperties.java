package com.yakmeogeotgae.auth.implement;

import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 32바이트는 HS256의 최소 키 길이다(RFC 7518). */
@ConfigurationProperties("jwt")
public record JwtProperties(String secret) {

    private static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.isBlank() || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException("jwt.secret(JWT_SECRET)은 32바이트 이상이어야 합니다.");
        }
    }

    /** 토큰을 발급하는 쪽과 확인하는 쪽이 같은 키를 쓰도록 한 곳에서 만든다. */
    public SecretKey signingKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

}
