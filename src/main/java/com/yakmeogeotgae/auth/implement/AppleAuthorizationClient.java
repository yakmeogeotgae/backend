package com.yakmeogeotgae.auth.implement;

/** 탈퇴할 때 Apple 토큰의 해지에 쓰는 Apple 연동. 외부 연동 계층이 구현한다(ADR-0010). */
public interface AppleAuthorizationClient {

    /**
     * 앱이 Apple 로그인으로 받은 ID 토큰을 확인하고, 계정과 그 토큰을 받은 앱 ID를 돌려준다. 토큰이 유효하지 않으면 {@code DEFAULT_UNAUTHENTICATED}, Apple을 쓸 수
     * 없으면 {@code AUTH_PROVIDER_UNAVAILABLE}로 거절한다.
     */
    AppleIdentity identify(String identityToken);

    /**
     * 인가 코드를 그 앱 ID로 Apple 토큰과 바꾸고, 받은 Apple 리프레시 토큰을 해지한다. Apple이 요청을 거절하면 {@code DEFAULT_UNAUTHENTICATED}, Apple을 쓸
     * 수 없으면 {@code AUTH_PROVIDER_UNAVAILABLE}로 실패한다.
     */
    void revoke(String clientId, String authorizationCode);

}
