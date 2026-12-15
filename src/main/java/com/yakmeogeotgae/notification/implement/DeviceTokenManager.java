package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.auth.domain.RefreshTokenEnded;
import com.yakmeogeotgae.auth.implement.RefreshTokenReader;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 삭제 상태로 남기면 같은 기기 토큰을 다시 등록하지 못하고 끝난 로그인의 기기 토큰이 남아, 행까지 지운다. */
@Component
@RequiredArgsConstructor
public class DeviceTokenManager {

    private final RefreshTokenReader refreshTokenReader;
    private final DeviceTokenRepository deviceTokenRepository;

    @Transactional
    public void register(Long refreshTokenId, String fcmToken) {
        refreshTokenReader.findLoggedIn(refreshTokenId);

        deviceTokenRepository.deleteAllByRefreshTokenIdOrFcmToken(refreshTokenId, fcmToken);
        deviceTokenRepository.save(DeviceToken.register(refreshTokenId, fcmToken));
    }

    @EventListener
    @Transactional
    public void deleteOfRefreshToken(RefreshTokenEnded refreshTokenEnded) {
        deviceTokenRepository.deleteByRefreshTokenId(refreshTokenEnded.refreshTokenId());
    }

}
