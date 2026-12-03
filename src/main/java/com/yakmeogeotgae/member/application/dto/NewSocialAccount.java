package com.yakmeogeotgae.member.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewSocialAccount(
    String provider,
    String providerToken
) {

    public static NewSocialAccount of(String provider, String providerToken) {
        return NewSocialAccount.builder()
            .provider(provider)
            .providerToken(providerToken)
            .build();
    }

}
