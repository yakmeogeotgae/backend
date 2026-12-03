package com.yakmeogeotgae.auth.application.dto;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record LoginCredential(
    SocialProvider provider,
    String providerToken
) {

    public static LoginCredential of(SocialProvider provider, String providerToken) {
        return LoginCredential.builder()
            .provider(provider)
            .providerToken(providerToken)
            .build();
    }

}
