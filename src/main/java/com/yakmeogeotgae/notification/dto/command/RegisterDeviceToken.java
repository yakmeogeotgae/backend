package com.yakmeogeotgae.notification.dto.command;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record RegisterDeviceToken(
    String refreshToken,
    String deviceToken
) {

    public static RegisterDeviceToken of(String refreshToken, String deviceToken) {
        return RegisterDeviceToken.builder()
            .refreshToken(refreshToken)
            .deviceToken(deviceToken)
            .build();
    }

}
