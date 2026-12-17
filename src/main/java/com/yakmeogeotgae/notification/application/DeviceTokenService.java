package com.yakmeogeotgae.notification.application;

import com.yakmeogeotgae.auth.implement.TokenType;
import com.yakmeogeotgae.auth.implement.TokenVerifier;
import com.yakmeogeotgae.notification.dto.command.RegisterDeviceToken;
import com.yakmeogeotgae.notification.implement.DeviceTokenManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceTokenService {

    private final TokenVerifier tokenVerifier;
    private final DeviceTokenManager deviceTokenManager;

    public void registerDeviceToken(RegisterDeviceToken registerDeviceToken) {
        Long memberId = tokenVerifier.verify(registerDeviceToken.refreshToken(), TokenType.REFRESH);
        deviceTokenManager.register(registerDeviceToken.refreshToken(), registerDeviceToken.deviceToken());

        log.info("[DeviceTokenService] 기기 토큰 등록 - memberId={}", memberId);
    }

}
