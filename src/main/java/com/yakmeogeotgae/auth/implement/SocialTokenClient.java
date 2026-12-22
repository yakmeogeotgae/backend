package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.SocialProvider;

public interface SocialTokenClient {

    SocialProvider provider();

    /**
     * 앱이 소셜 SDK로 받은 토큰을 확인하고 소셜 식별자를 돌려준다. 토큰이 유효하지 않으면 {@code DEFAULT_UNAUTHENTICATED}, nonce가 필요한
     * 제공자인데 nonce가 없으면 {@code DEFAULT_VALIDATION_FAILED}, 제공자를 쓸 수 없으면 {@code AUTH_PROVIDER_UNAVAILABLE}로 거절한다.
     *
     * @param nonce 앱이 보낸 nonce의 원래 값. 보내지 않았으면 {@code null}이다
     */
    String verify(String providerToken, String nonce);

}
