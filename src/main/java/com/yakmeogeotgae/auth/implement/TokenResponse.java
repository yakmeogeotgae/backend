package com.yakmeogeotgae.auth.implement;

import lombok.AccessLevel;
import lombok.Builder;

/** 서버가 발급한 액세스 토큰과 리프레시 토큰. 함께 발급하고 함께 돌려준다. */
@Builder(access = AccessLevel.PRIVATE)
public record TokenResponse(
    String accessToken,
    String refreshToken
) {

    public static TokenResponse of(String accessToken, String refreshToken) {
        return TokenResponse.builder()
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .build();
    }

}
