package com.yakmeogeotgae.member;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeAppleAuthorizationClient.Revocation;
import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.presentation.dto.AuthLoginRequest;
import com.yakmeogeotgae.auth.presentation.dto.AuthReissueRequest;
import com.yakmeogeotgae.member.presentation.dto.MemberWithdrawRequest;
import com.yakmeogeotgae.member.presentation.dto.SignUpResponse;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonContent;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

/** 가입한 회원이 탈퇴하고 같은 소셜 계정으로 다시 가입하는 시나리오다. 카카오와 Apple은 fake다. */
@E2ETest
@ExtendWith(OutputCaptureExtension.class)
@RequiredArgsConstructor
class WithdrawalE2ETest {

    private static final String APPLE_TOKEN = "apple-id-token-for-sign-up";
    private static final String APPLE_MEMBER_ID = "001234.apple-member.0001";
    private static final String CLIENT_ID = "com.yakmeogeotgae.android";
    private static final String CODE = "c1a2b3d4e5f6.0.abcd.authorization-code";
    private static final String IDENTITY_TOKEN = "eyJraWQiOiJhcHBsZSJ9.identity-token-for-withdrawal.signature";

    private static final String KAKAO_TOKEN = "kakao-token-1";

    private final FakeSocialTokenClients providers;
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbcTemplate;

    @LocalServerPort
    private int port;

    private RestTestClient client;

    @BeforeEach
    void setUp() {
        client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
        providers.kakao().confirm(KAKAO_TOKEN, "98765");
    }

    @Covers({"20:AC-1", "20:AC-5", "20:AC-6", "20:AC-7"})
    @Test
    void 탈퇴한_회원은_재발급도_로그인도_못_하고_다시_가입하면_새_회원이_된다() {
        String body = post("/v1/members", signUpBody(SocialProvider.KAKAO, KAKAO_TOKEN), 201);
        SignUpResponse first = dataOf(objectMapper, body, SignUpResponse.class);
        String accessToken = first.accessToken();

        send(HttpMethod.DELETE, "/v1/members/me", accessToken, 200);

        send(HttpMethod.GET, "/v1/members/me", accessToken, 404);
        post("/v1/auth/reissue", objectMapper.writeValueAsString(new AuthReissueRequest(first.refreshToken())), 401);
        post("/v1/auth/login", loginRequest(), 404);
        String second = post("/v1/members", signUpBody(SocialProvider.KAKAO, KAKAO_TOKEN), 201);
        assertThat(new JsonContent(second)).extractingPath("$.data.member.id").isNotEqualTo(first.member().id());
    }

    @Covers({"68:AC-1", "68:AC-8"})
    @Test
    void Apple_회원이_인가_코드와_ID_토큰으로_탈퇴하면_Apple_토큰이_해지되고_두_값은_로그와_DB에_남지_않는다(CapturedOutput output) {
        providers.apple().confirm(APPLE_TOKEN, APPLE_MEMBER_ID);
        providers.appleAuthorization().confirm(IDENTITY_TOKEN, APPLE_MEMBER_ID, CLIENT_ID);
        String signUp = post("/v1/members", signUpBody(SocialProvider.APPLE, APPLE_TOKEN), 201);
        String accessToken = dataOf(objectMapper, signUp, SignUpResponse.class).accessToken();

        client.method(HttpMethod.DELETE)
            .uri("/v1/members/me")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .contentType(MediaType.APPLICATION_JSON)
            .body(objectMapper.writeValueAsString(new MemberWithdrawRequest(CODE, IDENTITY_TOKEN)))
            .exchange()
            .expectStatus()
            .isEqualTo(200);

        assertThat(providers.appleAuthorization().revocations()).containsExactly(new Revocation(CLIENT_ID, CODE));
        send(HttpMethod.GET, "/v1/members/me", accessToken, 404);
        assertThat(output.getAll()).doesNotContain(CODE, IDENTITY_TOKEN);
        assertNotStored(CODE, IDENTITY_TOKEN);
    }

    private String signUpBody(SocialProvider provider, String providerToken) {
        var request = signUpRequest()
            .provider(provider)
            .providerToken(providerToken)
            .create();

        return objectMapper.writeValueAsString(request);
    }

    private String loginRequest() {
        return objectMapper.writeValueAsString(new AuthLoginRequest(SocialProvider.KAKAO, KAKAO_TOKEN));
    }

    private void assertNotStored(String... values) {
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

    private String post(String path, String requestBody, int expectedStatus) {
        return client.post()
            .uri(path)
            .contentType(MediaType.APPLICATION_JSON)
            .body(requestBody)
            .exchange()
            .expectStatus()
            .isEqualTo(expectedStatus)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    private void send(HttpMethod method, String path, String accessToken, int expectedStatus) {
        client.method(method)
            .uri(path)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .exchange()
            .expectStatus()
            .isEqualTo(expectedStatus);
    }

}
