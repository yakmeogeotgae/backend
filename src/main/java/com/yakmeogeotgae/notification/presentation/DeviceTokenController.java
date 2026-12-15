package com.yakmeogeotgae.notification.presentation;

import com.yakmeogeotgae.notification.application.DeviceTokenService;
import com.yakmeogeotgae.notification.dto.request.DeviceTokenRegisterRequest;
import com.yakmeogeotgae.shared.response.ApiResponse;
import com.yakmeogeotgae.shared.web.AuthRefreshTokenId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/device-token")
@RequiredArgsConstructor
class DeviceTokenController extends DeviceTokenControllerDocs {

    private final DeviceTokenService deviceTokenService;

    @Override
    @PutMapping
    public ApiResponse<Void> registerDeviceToken(
        @AuthRefreshTokenId Long refreshTokenId,
        @Valid @RequestBody DeviceTokenRegisterRequest request
    ) {
        deviceTokenService.registerDeviceToken(refreshTokenId, request.toRegisterDeviceToken());

        return ApiResponse.success();
    }

}
