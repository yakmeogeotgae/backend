package com.yakmeogeotgae.notification.dto.request;

import com.yakmeogeotgae.notification.dto.command.RegisterDeviceToken;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record DeviceTokenRegisterRequest(
    @NotBlank(message = "refreshToken은 필수입니다.")
    @Schema(description = "기기 토큰을 등록할 기기의 리프레시 토큰", example = "eyJhbGciOiJIUzI1NiJ9...")
    String refreshToken,

    @NotBlank(message = "deviceToken은 필수입니다.")
    @Schema(description = "FCM에서 받은 기기 토큰. 500자 이하다", example = "fMEQ8Rk2T0yX:APA91bH...")
    String deviceToken
) {

    public RegisterDeviceToken toRegisterDeviceToken() {
        return RegisterDeviceToken.of(refreshToken, deviceToken);
    }

}
