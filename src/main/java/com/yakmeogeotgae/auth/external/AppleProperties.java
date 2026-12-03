package com.yakmeogeotgae.auth.external;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Apple 연동 설정. {@code clientIds}는 ID 토큰의 대상으로 받을 앱 ID(iOS의 번들 ID, Android의 Services ID)의 목록이다.
 * 환경 변수 {@code APPLE_CLIENT_IDS}에서 쉼표로 나눠 받고, 비어 있으면 앱이 시작하지 못한다.
 */
@ConfigurationProperties("apple")
public record AppleProperties(
    List<String> clientIds,
    @DefaultValue("https://appleid.apple.com")
    String apiBaseUrl,
    @DefaultValue("3s")
    Duration timeout
) {

    public AppleProperties {
        if (clientIds == null || clientIds.stream().allMatch(String::isBlank)) {
            throw new IllegalArgumentException("apple.client-ids(APPLE_CLIENT_IDS)가 필요합니다.");
        }
        clientIds = clientIds.stream().filter(clientId -> !clientId.isBlank()).toList();
    }

}
