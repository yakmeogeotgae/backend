package com.yakmeogeotgae.auth.dto.result;

import com.yakmeogeotgae.auth.domain.SocialProvider;

import lombok.AccessLevel;
import lombok.Builder;

/** 제공자가 확인해 준 계정. */
@Builder(access = AccessLevel.PRIVATE)
public record SocialIdentity(
    SocialProvider provider,
    String socialId
) {

    public static SocialIdentity of(SocialProvider provider, String socialId) {
        return SocialIdentity.builder()
            .provider(provider)
            .socialId(socialId)
            .build();
    }

    public boolean isKakaoAccount() {
        return provider == SocialProvider.KAKAO;
    }

    public boolean isAppleAccount() {
        return provider == SocialProvider.APPLE;
    }

}
