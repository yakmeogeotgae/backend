package com.yakmeogeotgae.notification.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 알림을 받는 기기를 가리키는 FCM의 토큰. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class DeviceToken extends BaseEntity {

    @Column(nullable = false, unique = true)
    private Long refreshTokenId;

    @Column(nullable = false, unique = true)
    private String token;

    public static DeviceToken register(Long refreshTokenId, String token) {
        DeviceToken deviceToken = new DeviceToken();

        deviceToken.refreshTokenId = requireNonNull(refreshTokenId, "refreshTokenId");
        deviceToken.token = requireNonNull(token, "token");

        return deviceToken;
    }

}
