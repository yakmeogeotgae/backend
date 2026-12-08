package com.yakmeogeotgae.auth.input;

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
