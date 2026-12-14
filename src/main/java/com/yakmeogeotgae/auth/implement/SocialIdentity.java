package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.SocialProvider;

/** 제공자가 확인해 준 계정. */
public record SocialIdentity(
    SocialProvider provider,
    String providerMemberId
) {

    public boolean isAppleAccount() {
        return provider == SocialProvider.APPLE;
    }

}
