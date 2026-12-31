package com.yakmeogeotgae.auth.implement;

public interface KakaoConnectionClient {

    /**
     * 카카오계정과 이 앱의 연결을 끊는다. 이미 끊긴 연결이면 그대로 끝난다. 카카오가 어드민 키를 거절하면 {@code DEFAULT_UNAUTHENTICATED}, 카카오를 쓸 수 없으면
     * {@code AUTH_PROVIDER_UNAVAILABLE}로 실패한다.
     */
    void disconnect(String kakaoMemberId);

}
