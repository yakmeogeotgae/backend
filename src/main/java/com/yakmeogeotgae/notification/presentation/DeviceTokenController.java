package com.yakmeogeotgae.notification.presentation;

import com.yakmeogeotgae.notification.application.DeviceTokenService;
import com.yakmeogeotgae.notification.dto.request.DeviceTokenRegisterRequest;
import com.yakmeogeotgae.shared.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/device-token")
@RequiredArgsConstructor
class DeviceTokenController extends DeviceTokenControllerDocs {

    private final DeviceTokenService deviceTokenService;

    @Override
    @PutMapping
    public ApiResponse<Void> registerDeviceToken(@Valid @RequestBody DeviceTokenRegisterRequest request) {
        deviceTokenService.registerDeviceToken(request.toRegisterDeviceToken());

        return ApiResponse.success();
    }

}
