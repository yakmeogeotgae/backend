package com.yakmeogeotgae.auth;

import com.yakmeogeotgae.auth.domain.SocialProvider;

/**
 * {@link FakeSocialTokenClientsContextCustomizerFactory}가 실제 클라이언트를 이 fake로 바꾸고,
 * {@link FakeSocialTokenClientsResetListener}가 테스트마다 비운다.
 */
public final class FakeSocialTokenClients {

    private final FakeSocialTokenClient kakao = new FakeSocialTokenClient(SocialProvider.KAKAO);
    private final FakeSocialTokenClient apple = new FakeSocialTokenClient(SocialProvider.APPLE);
    private final FakeKakaoConnectionClient kakaoConnection = new FakeKakaoConnectionClient();
    private final FakeAppleAuthorizationClient appleAuthorization = new FakeAppleAuthorizationClient();

    public FakeSocialTokenClient kakao() {
        return kakao;
    }

    public FakeSocialTokenClient apple() {
        return apple;
    }

    public FakeKakaoConnectionClient kakaoConnection() {
        return kakaoConnection;
    }

    public FakeAppleAuthorizationClient appleAuthorization() {
        return appleAuthorization;
    }

    void reset() {
        kakao.reset();
        apple.reset();
        kakaoConnection.reset();
        appleAuthorization.reset();
    }

}
