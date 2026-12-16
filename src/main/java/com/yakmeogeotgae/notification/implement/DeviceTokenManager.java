package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.domain.RefreshTokenEnded;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 삭제 상태로 남기면 같은 기기 토큰을 다시 등록하지 못하고 끝난 로그인의 기기 토큰이 남아, 행까지 지운다. */
@Component
@RequiredArgsConstructor
public class DeviceTokenManager {

    private final RefreshTokenRepository refreshTokenRepository;
    private final DeviceTokenRepository deviceTokenRepository;

    /** 로그인의 행을 쓰기 잠금으로 읽어, 로그아웃과 겹치면 뒤의 요청이 앞의 결과를 본다. */
    @Transactional
    public void register(String refreshToken, String fcmToken) {
        RefreshToken login = refreshTokenRepository.findForUpdateByRefreshTokenHash(TokenHasher.hash(refreshToken))
            .filter(RefreshToken::isActive)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED));

        deviceTokenRepository.deleteAllByRefreshTokenIdOrFcmToken(login.getId(), fcmToken);
        deviceTokenRepository.save(DeviceToken.register(login.getId(), fcmToken));
    }

    @EventListener
    @Transactional
    public void deleteOfRefreshToken(RefreshTokenEnded refreshTokenEnded) {
        deviceTokenRepository.deleteByRefreshTokenId(refreshTokenEnded.refreshTokenId());
    }

    @Transactional
    public void deleteUnusable(List<String> fcmTokens) {
        deviceTokenRepository.deleteAllByFcmTokens(fcmTokens);
    }

}
