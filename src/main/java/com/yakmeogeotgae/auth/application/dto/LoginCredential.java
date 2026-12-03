package com.yakmeogeotgae.auth.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record LoginCredential(
    String provider,
    String providerToken
) {

    public static LoginCredential of(String provider, String providerToken) {
        return LoginCredential.builder()
            .provider(provider)
            .providerToken(providerToken)
            .build();
    }

}
