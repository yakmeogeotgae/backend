package com.yakmeogeotgae.e2e;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeAppleAuthorizationClient.Revocation;
import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.request.AuthLoginRequest;
import com.yakmeogeotgae.auth.dto.request.AuthLogoutRequest;
import com.yakmeogeotgae.auth.dto.request.AuthReissueRequest;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.member.dto.request.MemberWithdrawRequest;
import com.yakmeogeotgae.member.dto.response.SignUpResponse;
import com.yakmeogeotgae.shared.E2ERequests;
import com.yakmeogeotgae.shared.E2ETest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.test.json.JsonContent;
import tools.jackson.databind.ObjectMapper;

@E2ETest
@RequiredArgsConstructor
class AccountJourneyE2ETest {

    private static final String ID_TOKEN = "apple-id-token-1";
    private static final String NONCE = "apple-nonce-1";
    private static final String APPLE_MEMBER_ID = "001234.apple-member.0001";
    private static final String CLIENT_ID = "com.yakmeogeotgae.android";
    private static final String CODE = "c1a2b3d4e5f6.0.abcd.authorization-code";

    private final FakeSocialTokenClients providers;
    private final ObjectMapper objectMapper;

    @LocalServerPort
    private int port;

    private E2ERequests requests;

    @BeforeEach
    void setUp() {
        requests = new E2ERequests(port, objectMapper);
        providers.apple().confirm(ID_TOKEN, APPLE_MEMBER_ID);
        providers.appleAuthorization().confirm(ID_TOKEN, APPLE_MEMBER_ID, CLIENT_ID);
    }

    @Test
    void 가입하기_전에_로그인한_사람이_가입해_두_기기에서_쓰다가_로그아웃하고_탈퇴한_뒤_다시_가입하면_새_회원이_된다() {
        var login = new AuthLoginRequest(SocialProvider.APPLE, ID_TOKEN, NONCE);
        var notSignedUp = requests.send(HttpMethod.POST, "/api/v1/auth/login", null, requests.json(login), 404);
        var phone = signUp();
        var loggedIn = requests.send(HttpMethod.POST, "/api/v1/auth/login", null, requests.json(login), 200);
        var tablet = dataOf(objectMapper, loggedIn, TokenResponse.class);
        var body = reissue(tablet.refreshToken(), 200);
        var reissued = dataOf(objectMapper, body, TokenResponse.class);
        var logout = new AuthLogoutRequest(reissued.refreshToken());
        requests.send(HttpMethod.POST, "/api/v1/auth/logout", null, requests.json(logout), 200);

        reissue(reissued.refreshToken(), 401);
        requests.send(HttpMethod.GET, "/api/v1/members/me", reissued.accessToken(), null, 200);

        var withdraw = new MemberWithdrawRequest(CODE, ID_TOKEN, null);
        requests.send(HttpMethod.DELETE, "/api/v1/members/me", phone.accessToken(), requests.json(withdraw), 200);
        reissue(phone.refreshToken(), 401);
        requests.send(HttpMethod.GET, "/api/v1/members/me", phone.accessToken(), null, 404);
        var again = signUp();

        assertThat(new JsonContent(notSignedUp)).extractingPath("$.error.code").isEqualTo("MEMBER_NOT_SIGNED_UP");
        assertThat(providers.appleAuthorization().revocations()).containsExactly(new Revocation(CLIENT_ID, CODE));
        assertThat(again.member().id()).isNotEqualTo(phone.member().id());
    }

    private SignUpResponse signUp() {
        var request = signUpRequest()
            .provider(SocialProvider.APPLE)
            .providerToken(ID_TOKEN)
            .nonce(NONCE)
            .create();
        var body = requests.send(HttpMethod.POST, "/api/v1/members", null, requests.json(request), 201);

        return dataOf(objectMapper, body, SignUpResponse.class);
    }

    private String reissue(String refreshToken, int expectedStatus) {
        var request = new AuthReissueRequest(refreshToken);

        return requests.send(HttpMethod.POST, "/api/v1/auth/reissue", null, requests.json(request), expectedStatus);
    }

}
