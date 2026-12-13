package com.yakmeogeotgae.e2e;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeAppleAuthorizationClient.Revocation;
import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.presentation.dto.AuthLoginRequest;
import com.yakmeogeotgae.auth.presentation.dto.AuthLogoutRequest;
import com.yakmeogeotgae.auth.presentation.dto.AuthReissueRequest;
import com.yakmeogeotgae.auth.presentation.dto.LoginResponse;
import com.yakmeogeotgae.auth.presentation.dto.ReissueResponse;
import com.yakmeogeotgae.member.presentation.dto.MemberWithdrawRequest;
import com.yakmeogeotgae.member.presentation.dto.SignUpResponse;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ERequests;
import com.yakmeogeotgae.shared.E2ETest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.ObjectMapper;

/** 계정 여정. Apple로 가입한 회원이 두 기기를 쓰다가 한 기기에서 로그아웃하고, 탈퇴한 뒤 다시 가입한다. Apple은 fake다. */
@E2ETest
@RequiredArgsConstructor
class AccountJourneyE2ETest {

    private static final String ID_TOKEN = "apple-id-token-1";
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

    @Covers({"96:AC-7", "17:AC-1", "17:AC-6", "17:AC-9", "19:AC-1", "19:AC-2", "20:AC-1", "20:AC-3", "20:AC-5",
        "20:AC-7",
        "68:AC-1", "R-MEMBER-5"})
    @Test
    void 두_기기에서_쓰던_회원이_한_기기에서_로그아웃하고_탈퇴한_뒤_다시_가입하면_새_회원이_된다() {
        var phone = signUp();
        var login = new AuthLoginRequest(SocialProvider.APPLE, ID_TOKEN);
        var loggedIn = requests.send(HttpMethod.POST, "/v1/auth/login", null, requests.json(login), 200);
        var tablet = dataOf(objectMapper, loggedIn, LoginResponse.class);
        var body = reissue(tablet.refreshToken(), 200);
        var reissued = dataOf(objectMapper, body, ReissueResponse.class);
        var logout = new AuthLogoutRequest(reissued.refreshToken());
        requests.send(HttpMethod.POST, "/v1/auth/logout", null, requests.json(logout), 200);

        reissue(reissued.refreshToken(), 401);
        requests.send(HttpMethod.GET, "/v1/members/me", reissued.accessToken(), null, 200);

        var withdraw = new MemberWithdrawRequest(CODE, ID_TOKEN, null);
        requests.send(HttpMethod.DELETE, "/v1/members/me", phone.accessToken(), requests.json(withdraw), 200);
        reissue(phone.refreshToken(), 401);
        requests.send(HttpMethod.GET, "/v1/members/me", phone.accessToken(), null, 404);
        var again = signUp();

        assertThat(providers.appleAuthorization().revocations()).containsExactly(new Revocation(CLIENT_ID, CODE));
        assertThat(again.member().id()).isNotEqualTo(phone.member().id());
    }

    private SignUpResponse signUp() {
        var request = signUpRequest()
            .provider(SocialProvider.APPLE)
            .providerToken(ID_TOKEN)
            .create();
        var body = requests.send(HttpMethod.POST, "/v1/members", null, requests.json(request), 201);

        return dataOf(objectMapper, body, SignUpResponse.class);
    }

    private String reissue(String refreshToken, int expectedStatus) {
        var request = new AuthReissueRequest(refreshToken);

        return requests.send(HttpMethod.POST, "/v1/auth/reissue", null, requests.json(request), expectedStatus);
    }

}
