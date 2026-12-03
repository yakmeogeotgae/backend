package com.yakmeogeotgae.member.application.dto;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewSocialAccount(
    SocialProvider provider,
    String providerToken
) {

    public static NewSocialAccount of(SocialProvider provider, String providerToken) {
        return NewSocialAccount.builder()
            .provider(provider)
            .providerToken(providerToken)
            .build();
    }

}
