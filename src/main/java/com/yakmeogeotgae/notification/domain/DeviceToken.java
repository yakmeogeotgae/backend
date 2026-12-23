package com.yakmeogeotgae.notification.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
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

    private static final int FCM_TOKEN_MAX_LENGTH = 500;

    /** 이 기기의 로그인. 로그인 하나가 리프레시 토큰의 행 하나라 그 행의 ID로 가리킨다. 토큰의 원문이 아니다. 로그아웃하면 이 로그인의 기기 토큰만 지운다. */
    @Column(nullable = false, unique = true)
    private Long refreshTokenId;

    @Column(nullable = false, unique = true, length = FCM_TOKEN_MAX_LENGTH)
    private String fcmToken;

    public static DeviceToken register(Long refreshTokenId, String fcmToken) {
        requireNonNull(fcmToken, "fcmToken");
        validateFcmToken(fcmToken);

        DeviceToken deviceToken = new DeviceToken();

        deviceToken.refreshTokenId = requireNonNull(refreshTokenId, "refreshTokenId");
        deviceToken.fcmToken = fcmToken;

        return deviceToken;
    }

    private static void validateFcmToken(String fcmToken) {
        if (fcmToken.codePointCount(0, fcmToken.length()) > FCM_TOKEN_MAX_LENGTH) {
            throw CustomException.validation("deviceToken", "기기 토큰은 500자 이하여야 합니다.");
        }
    }

}
