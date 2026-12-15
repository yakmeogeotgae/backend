package com.yakmeogeotgae.auth.dto.command;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record ReissueRefreshToken(
    String refreshToken
) {

    public static ReissueRefreshToken from(String refreshToken) {
        return ReissueRefreshToken.builder()
            .refreshToken(refreshToken)
            .build();
    }

}
