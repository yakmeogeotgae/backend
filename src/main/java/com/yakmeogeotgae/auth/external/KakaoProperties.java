package com.yakmeogeotgae.auth.external;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** {@code adminKey}는 탈퇴한 회원의 카카오 연결을 해제할 때 쓰는 카카오 앱의 어드민 키다. */
@ConfigurationProperties("kakao")
public record KakaoProperties(
    String appId,
    String adminKey,
    @DefaultValue("https://kapi.kakao.com")
    String apiBaseUrl,
    @DefaultValue("3s")
    Duration timeout
) {

    public KakaoProperties {
        if (appId == null || appId.isBlank()) {
            throw new IllegalArgumentException("kakao.app-id(KAKAO_APP_ID)가 필요합니다.");
        }
        if (adminKey == null || adminKey.isBlank()) {
            throw new IllegalArgumentException("kakao.admin-key(KAKAO_ADMIN_KEY)가 필요합니다.");
        }
        if (!KakaoClient.SENDABLE_TOKEN.matcher(adminKey).matches()) {
            throw new IllegalArgumentException("kakao.admin-key(KAKAO_ADMIN_KEY)에 HTTP 헤더로 보낼 수 없는 문자가 있습니다.");
        }
    }

}
