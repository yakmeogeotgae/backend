package com.yakmeogeotgae.member.dto.command;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import lombok.AccessLevel;
import lombok.Builder;

/** nonce는 앱이 보내지 않았으면 {@code null}이다. */
@Builder(access = AccessLevel.PRIVATE)
public record NewSocialAccount(
    SocialProvider provider,
    String providerToken,
    String nonce
) {

    public static NewSocialAccount of(SocialProvider provider, String providerToken, String nonce) {
        return NewSocialAccount.builder()
            .provider(provider)
            .providerToken(providerToken)
            .nonce(nonce)
            .build();
    }

}
