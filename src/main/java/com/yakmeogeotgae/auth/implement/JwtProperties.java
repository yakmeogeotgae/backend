package com.yakmeogeotgae.auth.implement;

import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 서버 토큰의 서명 비밀 값. 환경 변수 {@code JWT_SECRET}으로 받고, HS256의 최소 키 길이(RFC 7518)인 32바이트보다 짧으면 앱이 시작하지 못한다. */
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
