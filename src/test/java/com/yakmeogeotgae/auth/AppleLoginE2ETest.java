package com.yakmeogeotgae.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;

/** Apple로 가입하고 로그인하는 시나리오를 요청부터 DB까지 잇고, ID 토큰이 저장되거나 로그에 남지 않는지 확인한다. 카카오와 Apple은 fake다. */
@E2ETest
@ExtendWith(OutputCaptureExtension.class)
class AppleLoginE2ETest {

    private static final String APPLE_MEMBER_ID = "001234.apple-member.0001";
    private static final String SIGN_UP_TOKEN = "APPLE-SECRET-ID-TOKEN-SIGN-UP";
    private static final String LOGIN_TOKEN = "APPLE-SECRET-ID-TOKEN-LOGIN";
    private static final String KAKAO_TOKEN = "kakao-token-1";

    private final RestTestClient client;
    private final JdbcTemplate jdbcTemplate;
    private final RefreshTokenRepository refreshTokenRepository;
    private final FakeSocialTokenClients providers;

    AppleLoginE2ETest(
        @LocalServerPort int port,
        JdbcTemplate jdbcTemplate,
        RefreshTokenRepository refreshTokenRepository,
        FakeSocialTokenClients providers
    ) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
        this.jdbcTemplate = jdbcTemplate;
        this.refreshTokenRepository = refreshTokenRepository;
        this.providers = providers;
    }

    @BeforeEach
    void confirmTokens() {
        providers.apple().confirm(SIGN_UP_TOKEN, APPLE_MEMBER_ID);
        providers.apple().confirm(LOGIN_TOKEN, APPLE_MEMBER_ID);
        providers.kakao().confirm(KAKAO_TOKEN, "98765");
    }

    @Covers({"19:AC-1", "19:AC-2"})
    @Test
    void Apple로_가입한_뒤_다시_로그인하면_같은_회원의_리프레시_토큰이_하나_더_생긴다() {
        String signUpBody = post("/v1/members", signUpRequest("APPLE", SIGN_UP_TOKEN), 201);

        String loginBody = post("/v1/auth/login", loginRequest("APPLE", LOGIN_TOKEN), 200);

        assertThat(count("member")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT provider FROM social_account", String.class)).isEqualTo("APPLE");
        assertThat(jdbcTemplate.queryForObject("SELECT provider_member_id FROM social_account", String.class))
            .isEqualTo(APPLE_MEMBER_ID);
        assertThat(memberOf(string(loginBody, "\"refreshToken\":\"")))
            .isEqualTo(memberOf(string(signUpBody, "\"refreshToken\":\"")));
    }

    @Covers("19:AC-3")
    @Test
    void 카카오와_Apple로_각각_가입한_사람은_로그인한_계정의_회원으로_들어간다() {
        String kakaoSignUp = post("/v1/members", signUpRequest("KAKAO", KAKAO_TOKEN), 201);
        String appleSignUp = post("/v1/members", signUpRequest("APPLE", SIGN_UP_TOKEN), 201);
        Long kakaoMemberId = memberOf(string(kakaoSignUp, "\"refreshToken\":\""));
        Long appleMemberId = memberOf(string(appleSignUp, "\"refreshToken\":\""));

        String appleLogin = post("/v1/auth/login", loginRequest("APPLE", LOGIN_TOKEN), 200);
        String kakaoLogin = post("/v1/auth/login", loginRequest("KAKAO", KAKAO_TOKEN), 200);

        assertThat(kakaoMemberId).isNotEqualTo(appleMemberId);
        assertThat(count("member")).isEqualTo(2);
        assertThat(memberOf(string(appleLogin, "\"refreshToken\":\""))).isEqualTo(appleMemberId);
        assertThat(memberOf(string(kakaoLogin, "\"refreshToken\":\""))).isEqualTo(kakaoMemberId);
    }

    @Covers("19:AC-7")
    @Test
    void Apple로_가입하고_로그인해도_ID_토큰은_어디에도_저장하지_않는다() {
        post("/v1/members", signUpRequest("APPLE", SIGN_UP_TOKEN), 201);
        post("/v1/auth/login", loginRequest("APPLE", LOGIN_TOKEN), 200);

        List<Map<String, Object>> columns = jdbcTemplate.queryForList("""
            SELECT table_name, column_name FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'
              AND (LOWER(data_type) LIKE '%char%' OR LOWER(data_type) LIKE '%text%')
            """);
        assertThat(columns).isNotEmpty();
        for (Map<String, Object> column : columns) {
            for (String idToken : List.of(SIGN_UP_TOKEN, LOGIN_TOKEN)) {
                Integer found = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM %s WHERE %s LIKE ?"
                        .formatted(column.get("table_name"), column.get("column_name")),
                    Integer.class,
                    "%" + idToken + "%"
                );
                assertThat(found).as("%s.%s", column.get("table_name"), column.get("column_name")).isZero();
            }
        }
    }

    @Covers("19:AC-7")
    @Test
    void Apple_가입과_로그인의_성공과_거절은_ID_토큰과_서버_토큰의_원문을_로그에_남기지_않는다(CapturedOutput output) {
        String signUpBody = post("/v1/members", signUpRequest("APPLE", SIGN_UP_TOKEN), 201);
        String loginBody = post("/v1/auth/login", loginRequest("APPLE", LOGIN_TOKEN), 200);

        // 이미 가입함(409), 가입하지 않은 계정(404), Apple의 거절(401), Apple의 장애(503)
        post("/v1/members", signUpRequest("APPLE", LOGIN_TOKEN), 409);
        String strangerToken = "APPLE-SECRET-ID-TOKEN-STRANGER";
        providers.apple().confirm(strangerToken, "001234.stranger.0001");
        post("/v1/auth/login", loginRequest("APPLE", strangerToken), 404);
        providers.apple().fail(ErrorCode.DEFAULT_UNAUTHENTICATED);
        post("/v1/auth/login", loginRequest("APPLE", LOGIN_TOKEN), 401);
        providers.apple().fail(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
        post("/v1/auth/login", loginRequest("APPLE", LOGIN_TOKEN), 503);

        assertThat(output.getAll()).contains("[MemberService] 가입 - memberId=")
            .contains("provider=APPLE")
            .contains("[GlobalExceptionHandler] 예외 응답 - code=AUTH_PROVIDER_UNAVAILABLE");
        assertThat(output.getAll())
            .doesNotContain(SIGN_UP_TOKEN)
            .doesNotContain(LOGIN_TOKEN)
            .doesNotContain(strangerToken)
            .doesNotContain(string(signUpBody, "\"accessToken\":\""))
            .doesNotContain(string(signUpBody, "\"refreshToken\":\""))
            .doesNotContain(string(loginBody, "\"accessToken\":\""))
            .doesNotContain(string(loginBody, "\"refreshToken\":\""));
    }

    private Integer count(String table) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    private Long memberOf(String refreshToken) {
        return refreshTokenRepository.findAll()
            .stream()
            .filter(saved -> saved.getRefreshTokenHash().equals(TokenHasher.hash(refreshToken)))
            .map(RefreshToken::getMemberId)
            .findFirst()
            .orElseThrow();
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

    private String signUpRequest(String provider, String providerToken) {
        return """
            {
              "provider": "%s",
              "providerToken": "%s",
              "nickname": "콩이 누나",
              "profileIcon": "ICON_1",
              "termsAgreed": true,
              "privacyAgreed": true,
              "ageConfirmed": true
            }
            """.formatted(provider, providerToken);
    }

    private String loginRequest(String provider, String providerToken) {
        return """
            {
              "provider": "%s",
              "providerToken": "%s"
            }
            """.formatted(provider, providerToken);
    }

    private String string(String json, String prefix) {
        int start = json.indexOf(prefix) + prefix.length();

        return json.substring(start, json.indexOf('"', start));
    }

}
