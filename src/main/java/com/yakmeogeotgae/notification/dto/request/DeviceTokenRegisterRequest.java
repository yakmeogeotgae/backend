package com.yakmeogeotgae.notification.dto.request;

import com.yakmeogeotgae.notification.dto.command.RegisterDeviceToken;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record DeviceTokenRegisterRequest(
    @NotBlank(message = "deviceToken은 필수입니다.")
    @Schema(description = "FCM에서 받은 기기 토큰", example = "fMEQ8Rk2T0yX:APA91bH...")
    String deviceToken
) {

    public RegisterDeviceToken toRegisterDeviceToken() {
        return RegisterDeviceToken.from(deviceToken);
    }

}
