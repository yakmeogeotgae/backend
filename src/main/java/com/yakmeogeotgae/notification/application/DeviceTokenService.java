package com.yakmeogeotgae.notification.application;

import com.yakmeogeotgae.notification.dto.command.RegisterDeviceToken;
import com.yakmeogeotgae.notification.implement.DeviceTokenManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceTokenService {

    private final DeviceTokenManager deviceTokenManager;

    public void registerDeviceToken(Long refreshTokenId, RegisterDeviceToken registerDeviceToken) {
        deviceTokenManager.register(refreshTokenId, registerDeviceToken.deviceToken());

        log.info("[DeviceTokenService] 기기 토큰 등록 - refreshTokenId={}", refreshTokenId);
    }

}
