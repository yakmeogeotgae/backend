package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.dto.result.AppleIdentity;

public interface AppleAuthorizationClient {

    /**
     * nonce는 확인하지 않는다. 토큰이 유효하지 않으면 {@code DEFAULT_UNAUTHENTICATED}, Apple을 쓸 수
     * 없으면 {@code AUTH_PROVIDER_UNAVAILABLE}로 거절한다.
     */
    AppleIdentity identify(String identityToken);

    /**
     * 인가 코드를 그 앱 ID로 Apple 토큰과 바꾸고, 받은 Apple 리프레시 토큰을 해지한다. Apple이 요청을 거절하면 {@code DEFAULT_UNAUTHENTICATED}, Apple을 쓸
     * 수 없으면 {@code AUTH_PROVIDER_UNAVAILABLE}로 실패한다.
     */
    void revoke(String clientId, String authorizationCode);

}
