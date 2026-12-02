package com.yakmeogeotgae.auth.infrastructure;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** 카카오 연동 설정. {@code appId}는 환경 변수 {@code KAKAO_APP_ID}로 받고, 비어 있으면 앱이 시작하지 못한다. */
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
