package com.yakmeogeotgae.auth.dto.result;

import com.yakmeogeotgae.auth.domain.SocialProvider;

import lombok.AccessLevel;
import lombok.Builder;

/** 제공자가 확인해 준 계정. */
@Builder(access = AccessLevel.PRIVATE)
public record SocialIdentity(
    SocialProvider provider,
    String providerMemberId
) {

    public static SocialIdentity of(SocialProvider provider, String providerMemberId) {
        return SocialIdentity.builder()
            .provider(provider)
            .providerMemberId(providerMemberId)
            .build();
    }

    public boolean isAppleAccount() {
        return provider == SocialProvider.APPLE;
    }

}
