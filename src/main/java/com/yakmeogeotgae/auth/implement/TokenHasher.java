package com.yakmeogeotgae.auth.implement;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** 리프레시 토큰의 원문을 저장하지 않으려고 DB에는 SHA-256 해시(소문자 16진수 64자)를 둔다. */
public final class TokenHasher {

    private TokenHasher() {
    }

    public static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // 자바는 SHA-256을 반드시 제공한다.
            throw new IllegalStateException(e);
        }
    }

}
