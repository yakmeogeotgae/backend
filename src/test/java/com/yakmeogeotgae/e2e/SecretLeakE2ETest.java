package com.yakmeogeotgae.e2e;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.request.AuthLoginRequest;
import com.yakmeogeotgae.auth.dto.request.AuthLogoutRequest;
import com.yakmeogeotgae.auth.dto.request.AuthReissueRequest;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.auth.implement.JwtProperties;
import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.member.dto.request.MemberWithdrawRequest;
import com.yakmeogeotgae.member.dto.response.SignUpResponse;
import com.yakmeogeotgae.notification.dto.request.DeviceTokenRegisterRequest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ERequests;
import com.yakmeogeotgae.shared.E2ETest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonContent;
import tools.jackson.databind.ObjectMapper;

@E2ETest
@ExtendWith(OutputCaptureExtension.class)
@RequiredArgsConstructor
class SecretLeakE2ETest {

    private static final String KAKAO_TOKEN = "KAKAO-SECRET-TOKEN-0001";
    private static final String APPLE_TOKEN = "APPLE-SECRET-ID-TOKEN-0001";
    private static final String OTHER_APPLE_TOKEN = "APPLE-SECRET-ID-TOKEN-0002";
    private static final String CLIENT_ID = "com.yakmeogeotgae.android";
    private static final String CODE = "c1a2b3d4e5f6.0.abcd.authorization-code";
    private static final String DEVICE_TOKEN = "DEVICE-SECRET-TOKEN-0001";
    private static final String GARBAGE_TOKEN = "garbage.SECRET-TOKEN.0003";

    private final FakeSocialTokenClients providers;
    private final JwtProperties jwtProperties;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @LocalServerPort
    private int port;

    private E2ERequests requests;

    @BeforeEach
    void setUp() {
        requests = new E2ERequests(port, objectMapper);
        providers.kakao().confirm(KAKAO_TOKEN, "98765");
        providers.apple().confirm(APPLE_TOKEN, "001234.apple-member.0001");
        providers.apple().confirm(OTHER_APPLE_TOKEN, "001234.apple-member.0002");
        providers.appleAuthorization().confirm(APPLE_TOKEN, "001234.apple-member.0001", CLIENT_ID);
        providers.appleAuthorization().confirm(OTHER_APPLE_TOKEN, "001234.apple-member.0002", CLIENT_ID);
    }

    @Covers({"96:AC-8", "15:AC-19", "16:AC-2", "16:AC-4", "16:AC-5", "16:AC-6", "16:AC-9", "17:AC-14", "19:AC-7",
        "21:AC-10", "68:AC-8", "193:AC-7", "193:AC-10"})
    @Test
    void 성공하거나_실패한_요청의_비밀_값은_로그와_DB에_남지_않고_인증_거절의_응답은_모두_같다(CapturedOutput output) {
        var kakao = signUp(SocialProvider.KAKAO, KAKAO_TOKEN);
        var apple = signUp(SocialProvider.APPLE, APPLE_TOKEN);
        var otherApple = signUp(SocialProvider.APPLE, OTHER_APPLE_TOKEN);
        post("/v1/members", signUpBody(SocialProvider.KAKAO, KAKAO_TOKEN, "콩이 누나"), 409);
        post("/v1/members", signUpBody(SocialProvider.KAKAO, KAKAO_TOKEN, "ㅋㅋ"), 400);

        var loggedIn = post("/v1/auth/login", loginBody(SocialProvider.KAKAO, KAKAO_TOKEN), 200);
        var login = dataOf(objectMapper, loggedIn, TokenResponse.class);
        var appleLoggedIn = post("/v1/auth/login", loginBody(SocialProvider.APPLE, APPLE_TOKEN), 200);
        var appleLogin = dataOf(objectMapper, appleLoggedIn, TokenResponse.class);
        post("/v1/auth/login", loginBody(SocialProvider.KAKAO, KAKAO_TOKEN).replace("KAKAO\"", "GOOGLE\""), 400);
        providers.kakao().confirm(KAKAO_TOKEN, "11111");
        post("/v1/auth/login", loginBody(SocialProvider.KAKAO, KAKAO_TOKEN), 404);
        providers.kakao().fail(ErrorCode.DEFAULT_UNAUTHENTICATED);
        var providerRejected = post("/v1/auth/login", loginBody(SocialProvider.KAKAO, KAKAO_TOKEN), 401);
        post("/v1/members", signUpBody(SocialProvider.KAKAO, KAKAO_TOKEN, "콩이 누나"), 401);
        providers.kakao().fail(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
        post("/v1/auth/login", loginBody(SocialProvider.KAKAO, KAKAO_TOKEN), 503);
        post("/v1/members", signUpBody(SocialProvider.KAKAO, KAKAO_TOKEN, "콩이 누나"), 503);
        providers.apple().fail(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
        post("/v1/auth/login", loginBody(SocialProvider.APPLE, APPLE_TOKEN), 503);

        var body = post("/v1/auth/reissue", reissueBody(kakao.refreshToken()), 200);
        var reissued = dataOf(objectMapper, body, TokenResponse.class);
        var replaced = post("/v1/auth/reissue", reissueBody(kakao.refreshToken()), 401);
        var accessAsRefresh = post("/v1/auth/reissue", reissueBody(reissued.accessToken()), 401);
        post("/v1/auth/reissue", "{\"refreshToken\": \"%s\"".formatted(reissued.refreshToken()), 400);
        post("/v1/auth/reissue", "{\"refreshToken\": [\"%s\"]}".formatted(reissued.refreshToken()), 400);
        post("/v1/auth/logout", "{\"refreshToken\": \"%s\"".formatted(reissued.refreshToken()), 400);
        post("/v1/auth/logout", logoutBody(reissued.refreshToken()), 200);
        post("/v1/auth/logout", logoutBody(reissued.refreshToken()), 200);
        var loggedOut = post("/v1/auth/reissue", reissueBody(reissued.refreshToken()), 401);

        var device = deviceTokenBody(apple.refreshToken());
        requests.send(HttpMethod.PUT, "/v1/device-token", null, device, 200);
        requests.send(HttpMethod.PUT, "/v1/device-token", null, device.substring(1), 400);
        var loggedOutDevice = requests
            .send(HttpMethod.PUT, "/v1/device-token", null, deviceTokenBody(reissued.refreshToken()), 401);

        var expiredToken = expiredAccessToken();
        var myInfo = requests.send(HttpMethod.GET, "/v1/members/me", apple.accessToken(), null, 200);
        var noHeader = requests.send(HttpMethod.GET, "/v1/members/me", null, null, 401);
        var garbage = requests.send(HttpMethod.GET, "/v1/members/me", GARBAGE_TOKEN, null, 401);
        var expired = requests.send(HttpMethod.GET, "/v1/members/me", expiredToken, null, 401);
        var refreshAsAccess = requests.send(HttpMethod.GET, "/v1/members/me", apple.refreshToken(), null, 401);

        var serverTokens = Stream.of(
            List.of(kakao.accessToken(), kakao.refreshToken()),
            List.of(apple.accessToken(), apple.refreshToken()),
            List.of(otherApple.accessToken(), otherApple.refreshToken()),
            List.of(login.accessToken(), login.refreshToken()),
            List.of(appleLogin.accessToken(), appleLogin.refreshToken()),
            List.of(reissued.accessToken(), reissued.refreshToken())
        ).flatMap(List::stream).toList();
        var notStored = new ArrayList<>(
            List.of(
                KAKAO_TOKEN,
                APPLE_TOKEN,
                OTHER_APPLE_TOKEN,
                CODE,
                kakao.refreshToken(),
                apple.refreshToken(),
                otherApple.refreshToken(),
                login.refreshToken(),
                appleLogin.refreshToken(),
                reissued.refreshToken()
            )
        );
        assertNotStored(notStored);

        var withdraw = requests.json(new MemberWithdrawRequest(CODE, APPLE_TOKEN, null));
        requests.send(HttpMethod.DELETE, "/v1/members/me", apple.accessToken(), withdraw.substring(1), 400);
        requests.send(HttpMethod.DELETE, "/v1/members/me", apple.accessToken(), withdraw, 200);
        var withdrawnAgain = requests.send(HttpMethod.DELETE, "/v1/members/me", apple.accessToken(), withdraw, 404);
        providers.appleAuthorization().failRevoke(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
        var otherWithdraw = requests.json(new MemberWithdrawRequest(CODE, OTHER_APPLE_TOKEN, null));
        requests.send(HttpMethod.DELETE, "/v1/members/me", otherApple.accessToken(), otherWithdraw, 200);

        notStored.add(DEVICE_TOKEN);
        assertNotStored(notStored);
        var secrets = new ArrayList<>(serverTokens);
        secrets.addAll(List.of(KAKAO_TOKEN, APPLE_TOKEN, OTHER_APPLE_TOKEN, CODE, DEVICE_TOKEN));
        secrets.addAll(List.of(GARBAGE_TOKEN, expiredToken));
        assertThat(output.getAll()).contains("[MemberService] 가입 - memberId=")
            .contains("[AuthService] 로그인 - memberId=")
            .contains("[AuthService] 토큰 재발급 - memberId=")
            .contains("[RefreshTokenManager] 로그아웃 - memberId=")
            .contains("[DeviceTokenService] 기기 토큰 등록 - memberId=")
            .contains("[MemberService] 탈퇴 - memberId=")
            .contains("[AppleTokenRevoker] Apple 토큰 해지 - memberId=")
            .contains("[AppleTokenRevoker] Apple 토큰 해지 실패 - memberId=")
            .contains("[AccessTokenAuthenticationFilter] 액세스 토큰 거절 - path=/v1/members/me")
            .contains("[GlobalExceptionHandler] 예외 응답 - code=AUTH_PROVIDER_UNAVAILABLE")
            .doesNotContain(secrets);
        assertThat(new JsonContent(noHeader)).extractingPath("$.error.code").isEqualTo("DEFAULT_UNAUTHENTICATED");
        assertThat(
            List.of(
                garbage,
                expired,
                refreshAsAccess,
                providerRejected,
                replaced,
                accessAsRefresh,
                loggedOut,
                loggedOutDevice
            )
        ).containsOnly(noHeader);
        assertThat(List.of(noHeader, myInfo, withdrawnAgain))
            .allSatisfy(response -> assertThat(response).doesNotContain(secrets));
    }

    private SignUpResponse signUp(SocialProvider provider, String providerToken) {
        var body = post("/v1/members", signUpBody(provider, providerToken, "콩이 누나"), 201);

        return dataOf(objectMapper, body, SignUpResponse.class);
    }

    private String signUpBody(SocialProvider provider, String providerToken, String nickname) {
        var request = signUpRequest()
            .provider(provider)
            .providerToken(providerToken)
            .nickname(nickname)
            .create();

        return requests.json(request);
    }

    private String loginBody(SocialProvider provider, String providerToken) {
        return requests.json(new AuthLoginRequest(provider, providerToken));
    }

    private String reissueBody(String refreshToken) {
        return requests.json(new AuthReissueRequest(refreshToken));
    }

    private String logoutBody(String refreshToken) {
        return requests.json(new AuthLogoutRequest(refreshToken));
    }

    private String deviceTokenBody(String refreshToken) {
        return requests.json(new DeviceTokenRegisterRequest(refreshToken, DEVICE_TOKEN));
    }

    private String expiredAccessToken() {
        var past = Clock.fixed(Instant.parse("2020-01-01T00:00:00Z"), ZoneId.of("Asia/Seoul"));

        return new TokenIssuer(jwtProperties, past).issueAccessToken(1L, 1L);
    }

    private void assertNotStored(List<String> values) {
        List<Map<String, Object>> columns = jdbcTemplate.queryForList("""
            SELECT table_name, column_name FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'
              AND (LOWER(data_type) LIKE '%char%' OR LOWER(data_type) LIKE '%text%')
            """);
        assertThat(columns).isNotEmpty();
        for (Map<String, Object> column : columns) {
            for (String value : values) {
                Integer found = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM %s WHERE %s LIKE ?"
                        .formatted(column.get("table_name"), column.get("column_name")),
                    Integer.class,
                    "%" + value + "%"
                );
                assertThat(found).as("%s.%s", column.get("table_name"), column.get("column_name")).isZero();
            }
        }
    }

    private String post(String path, String body, int expectedStatus) {
        return requests.send(HttpMethod.POST, path, null, body, expectedStatus);
    }

}
