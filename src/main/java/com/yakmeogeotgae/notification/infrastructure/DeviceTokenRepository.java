package com.yakmeogeotgae.notification.infrastructure;

import com.yakmeogeotgae.notification.domain.DeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

    @Modifying
    @Query("""
        DELETE FROM DeviceToken deviceToken
        WHERE deviceToken.refreshTokenId = :refreshTokenId
           OR deviceToken.fcmToken = :fcmToken
        """)
    void deleteAllByRefreshTokenIdOrFcmToken(Long refreshTokenId, String fcmToken);

    @Modifying
    @Query("""
        DELETE FROM DeviceToken deviceToken
        WHERE deviceToken.refreshTokenId = :refreshTokenId
        """)
    void deleteByRefreshTokenId(Long refreshTokenId);

}
