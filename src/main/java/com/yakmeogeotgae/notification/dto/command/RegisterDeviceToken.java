package com.yakmeogeotgae.notification.dto.command;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record RegisterDeviceToken(
    String deviceToken
) {

    public static RegisterDeviceToken from(String deviceToken) {
        return RegisterDeviceToken.builder()
            .deviceToken(deviceToken)
            .build();
    }

}
