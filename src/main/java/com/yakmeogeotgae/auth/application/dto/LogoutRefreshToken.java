package com.yakmeogeotgae.auth.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record LogoutRefreshToken(
    String refreshToken
) {

    public static LogoutRefreshToken from(String refreshToken) {
        return LogoutRefreshToken.builder()
            .refreshToken(refreshToken)
            .build();
    }

}
