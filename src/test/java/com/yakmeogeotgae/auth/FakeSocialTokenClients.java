package com.yakmeogeotgae.auth;

import com.yakmeogeotgae.auth.domain.SocialProvider;

/**
 * Spring 테스트에서 실제 소셜 로그인 클라이언트와 Apple 토큰 해지의 클라이언트 대신 쓰는 fake 모음. 테스트는 생성자로 받는다.
 *
 * <p>
 * {@link FakeSocialTokenClientsContextCustomizerFactory}가 모든 Spring 테스트에서 실제 클라이언트를 이 fake로 바꾸고,
 * {@link FakeSocialTokenClientsResetListener}가 테스트마다 비운다.
 */
public final class FakeSocialTokenClients {

    private final FakeSocialTokenClient kakao = new FakeSocialTokenClient(SocialProvider.KAKAO);
    private final FakeSocialTokenClient apple = new FakeSocialTokenClient(SocialProvider.APPLE);
    private final FakeAppleAuthorizationClient appleAuthorization = new FakeAppleAuthorizationClient();

    public FakeSocialTokenClient kakao() {
        return kakao;
    }

    public FakeSocialTokenClient apple() {
        return apple;
    }

    /** 탈퇴할 때 Apple 토큰의 해지를 대신한다. */
    public FakeAppleAuthorizationClient appleAuthorization() {
        return appleAuthorization;
    }

    void reset() {
        kakao.reset();
        apple.reset();
        appleAuthorization.reset();
    }

}
