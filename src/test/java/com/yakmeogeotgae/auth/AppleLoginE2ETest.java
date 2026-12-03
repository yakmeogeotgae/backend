package com.yakmeogeotgae.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

/** Apple로 가입하고 로그인하는 시나리오를 요청부터 DB까지 잇고, ID 토큰이 저장되거나 로그에 남지 않는지 확인한다. 카카오와 Apple은 가짜 서버다. */
@E2ETest
@ExtendWith(OutputCaptureExtension.class)
class AppleLoginE2ETest {

    private static final String APPLE_MEMBER_ID = "001234.apple-member.0001";
    private static final FakeKakaoServer KAKAO = new FakeKakaoServer();
    private static final FakeAppleServer APPLE = new FakeAppleServer();

    private final RestTestClient client;
    private final JdbcTemplate jdbcTemplate;
    private final RefreshTokenRepository refreshTokenRepository;

    AppleLoginE2ETest(
        @LocalServerPort int port,
        JdbcTemplate jdbcTemplate,
        RefreshTokenRepository refreshTokenRepository
    ) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
        this.jdbcTemplate = jdbcTemplate;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @DynamicPropertySource
    static void providerProperties(DynamicPropertyRegistry registry) {
        registry.add("kakao.api-base-url", KAKAO::baseUrl);
        registry.add("apple.api-base-url", APPLE::baseUrl);
    }

    @AfterAll
    static void stopProviders() {
        KAKAO.close();
        APPLE.close();
    }

    @BeforeEach
    void resetProviders() {
        KAKAO.reset();
        APPLE.reset();
    }

    @Covers({"19:AC-1", "19:AC-2"})
    @Test
    void Apple로_가입한_뒤_다시_로그인하면_같은_회원의_리프레시_토큰이_하나_더_생긴다() {
        String signUpBody = post("/v1/members", signUpRequest("APPLE", APPLE.idToken(APPLE_MEMBER_ID)), 201);

        String loginBody = post("/v1/auth/login", loginRequest("APPLE", APPLE.idToken(APPLE_MEMBER_ID)), 200);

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
        String kakaoSignUp = post("/v1/members", signUpRequest("KAKAO", "kakao-token-1"), 201);
        String appleSignUp = post("/v1/members", signUpRequest("APPLE", APPLE.idToken(APPLE_MEMBER_ID)), 201);
        Long kakaoMemberId = memberOf(string(kakaoSignUp, "\"refreshToken\":\""));
        Long appleMemberId = memberOf(string(appleSignUp, "\"refreshToken\":\""));

        String appleLogin = post("/v1/auth/login", loginRequest("APPLE", APPLE.idToken(APPLE_MEMBER_ID)), 200);
        String kakaoLogin = post("/v1/auth/login", loginRequest("KAKAO", "kakao-token-1"), 200);

        assertThat(kakaoMemberId).isNotEqualTo(appleMemberId);
        assertThat(count("member")).isEqualTo(2);
        assertThat(memberOf(string(appleLogin, "\"refreshToken\":\""))).isEqualTo(appleMemberId);
        assertThat(memberOf(string(kakaoLogin, "\"refreshToken\":\""))).isEqualTo(kakaoMemberId);
    }

    @Covers("19:AC-7")
    @Test
    void Apple로_가입하고_로그인해도_ID_토큰은_어디에도_저장하지_않는다() {
        String signUpToken = APPLE.idToken(APPLE_MEMBER_ID);
        String loginToken = APPLE.idToken(builder -> builder.subject(APPLE_MEMBER_ID).id("login"));
        post("/v1/members", signUpRequest("APPLE", signUpToken), 201);
        post("/v1/auth/login", loginRequest("APPLE", loginToken), 200);

        List<Map<String, Object>> columns = jdbcTemplate.queryForList("""
            SELECT table_name, column_name FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'
              AND (LOWER(data_type) LIKE '%char%' OR LOWER(data_type) LIKE '%text%')
            """);
        assertThat(columns).isNotEmpty();
        for (Map<String, Object> column : columns) {
            for (String idToken : List.of(signUpToken, loginToken)) {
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
        String signUpToken = APPLE.idToken(APPLE_MEMBER_ID);
        String signUpBody = post("/v1/members", signUpRequest("APPLE", signUpToken), 201);
        String loginToken = APPLE.idToken(builder -> builder.subject(APPLE_MEMBER_ID).id("login"));
        String loginBody = post("/v1/auth/login", loginRequest("APPLE", loginToken), 200);

        // 이미 가입함(409), 가입하지 않은 계정(404), Apple의 거절(401), Apple의 장애(503)
        String duplicateToken = APPLE.idToken(builder -> builder.subject(APPLE_MEMBER_ID).id("duplicate"));
        post("/v1/members", signUpRequest("APPLE", duplicateToken), 409);
        String strangerToken = APPLE.idToken("001234.stranger.0001");
        post("/v1/auth/login", loginRequest("APPLE", strangerToken), 404);
        String wrongIssuerToken = APPLE.idToken(builder -> builder.issuer("https://evil.example.com"));
        post("/v1/auth/login", loginRequest("APPLE", wrongIssuerToken), 401);
        String unavailableToken = APPLE.idToken(builder -> builder.subject(APPLE_MEMBER_ID).id("unavailable"));
        APPLE.respond(500, "{}");
        post("/v1/auth/login", loginRequest("APPLE", unavailableToken), 503);

        assertThat(output.getAll()).contains("[MemberService] 가입 - memberId=")
            .contains("provider=APPLE")
            .contains("[GlobalExceptionHandler] 예외 응답 - code=AUTH_PROVIDER_UNAVAILABLE");
        assertThat(output.getAll())
            .doesNotContain(signUpToken)
            .doesNotContain(loginToken)
            .doesNotContain(duplicateToken)
            .doesNotContain(strangerToken)
            .doesNotContain(wrongIssuerToken)
            .doesNotContain(unavailableToken)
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
