package com.yakmeogeotgae.auth.external;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("kakao")
public record KakaoProperties(
    String appId,
    @DefaultValue("https://kapi.kakao.com")
    String apiBaseUrl,
    @DefaultValue("3s")
    Duration timeout
) {

    public KakaoProperties {
        if (appId == null || appId.isBlank()) {
            throw new IllegalArgumentException("kakao.app-id(KAKAO_APP_ID)가 필요합니다.");
        }
    }

}
