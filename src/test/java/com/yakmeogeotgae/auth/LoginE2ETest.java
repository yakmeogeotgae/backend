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

/** 가입한 뒤 로그인하는 시나리오를 요청부터 DB까지 잇고, 토큰이 저장되거나 로그에 남지 않는지 확인한다. 카카오는 가짜 서버다. */
@E2ETest
@ExtendWith(OutputCaptureExtension.class)
class LoginE2ETest {

    private static final String KAKAO_TOKEN = "KAKAO-SECRET-TOKEN-0001";
    private static final FakeKakaoServer KAKAO = new FakeKakaoServer();

    private final RestTestClient client;
    private final JdbcTemplate jdbcTemplate;
    private final RefreshTokenRepository refreshTokenRepository;

    LoginE2ETest(@LocalServerPort int port, JdbcTemplate jdbcTemplate, RefreshTokenRepository refreshTokenRepository) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
        this.jdbcTemplate = jdbcTemplate;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @DynamicPropertySource
    static void kakaoProperties(DynamicPropertyRegistry registry) {
        registry.add("kakao.api-base-url", KAKAO::baseUrl);
    }

    @AfterAll
    static void stopKakao() {
        KAKAO.close();
    }

    @BeforeEach
    void resetKakao() {
        KAKAO.reset();
        KAKAO.respond(200, FakeKakaoServer.tokenInfo(98765L, 12345L));
    }

    @Covers({"21:AC-1", "21:AC-2", "21:AC-8"})
    @Test
    void 가입한_뒤_다시_로그인하면_같은_회원의_리프레시_토큰이_하나_더_생기고_앞의_리프레시_토큰은_그대로다() {
        String signUpBody = post("/v1/members", signUpRequest(), 201);
        String signUpRefreshToken = string(signUpBody, "\"refreshToken\":\"");

        String loginBody = post("/v1/auth/login", loginRequest(KAKAO_TOKEN), 200);

        String loginRefreshToken = string(loginBody, "\"refreshToken\":\"");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM member", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM social_account", Integer.class)).isEqualTo(1);
        List<RefreshToken> refreshTokens = refreshTokenRepository.findAll();
        assertThat(refreshTokens).hasSize(2);
        assertThat(refreshTokens).extracting(RefreshToken::getMemberId)
            .containsOnly(refreshTokens.getFirst().getMemberId());
        assertThat(refreshTokens).extracting(RefreshToken::getRefreshTokenHash)
            .containsExactlyInAnyOrder(TokenHasher.hash(signUpRefreshToken), TokenHasher.hash(loginRefreshToken));
    }

    @Covers("21:AC-10")
    @Test
    void 로그인해도_카카오_토큰은_어디에도_저장하지_않는다() {
        post("/v1/members", signUpRequest(), 201);
        post("/v1/auth/login", loginRequest(KAKAO_TOKEN), 200);

        List<Map<String, Object>> columns = jdbcTemplate.queryForList("""
            SELECT table_name, column_name FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'
              AND (LOWER(data_type) LIKE '%char%' OR LOWER(data_type) LIKE '%text%')
            """);
        assertThat(columns).isNotEmpty();
        for (Map<String, Object> column : columns) {
            Integer found = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM %s WHERE %s LIKE ?"
                    .formatted(column.get("table_name"), column.get("column_name")),
                Integer.class,
                "%" + KAKAO_TOKEN + "%"
            );
            assertThat(found).as("%s.%s", column.get("table_name"), column.get("column_name")).isZero();
        }
    }

    @Covers("21:AC-10")
    @Test
    void 로그인의_성공과_거절은_카카오_토큰과_서버_토큰의_원문을_로그에_남기지_않는다(CapturedOutput output) {
        post("/v1/members", signUpRequest(), 201);
        String body = post("/v1/auth/login", loginRequest(KAKAO_TOKEN), 200);
        String accessToken = string(body, "\"accessToken\":\"");
        String refreshToken = string(body, "\"refreshToken\":\"");

        // 가입하지 않은 계정(404), 입력 거절(400), 카카오의 거절(401), 카카오의 장애(503)
        KAKAO.respond(200, FakeKakaoServer.tokenInfo(11111L, 12345L));
        post("/v1/auth/login", loginRequest(KAKAO_TOKEN), 404);
        post("/v1/auth/login", loginRequest(KAKAO_TOKEN).replace("KAKAO\"", "GOOGLE\""), 400);
        KAKAO.respond(401, "{\"msg\":\"invalid\",\"code\":-401}");
        post("/v1/auth/login", loginRequest(KAKAO_TOKEN), 401);
        KAKAO.respond(500, "{}");
        post("/v1/auth/login", loginRequest(KAKAO_TOKEN), 503);

        assertThat(output.getAll()).contains("[AuthService] 로그인 - memberId=")
            .contains("[GlobalExceptionHandler] 예외 응답 - code=MEMBER_NOT_SIGNED_UP")
            .contains("[GlobalExceptionHandler] 예외 응답 - code=AUTH_PROVIDER_UNAVAILABLE");
        assertThat(output.getAll())
            .doesNotContain(KAKAO_TOKEN)
            .doesNotContain(accessToken)
            .doesNotContain(refreshToken);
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

    private String signUpRequest() {
        return """
            {
              "provider": "KAKAO",
              "providerToken": "%s",
              "nickname": "콩이 누나",
              "profileIcon": "ICON_1",
              "termsAgreed": true,
              "privacyAgreed": true,
              "ageConfirmed": true
            }
            """.formatted(KAKAO_TOKEN);
    }

    private String loginRequest(String providerToken) {
        return """
            {
              "provider": "KAKAO",
              "providerToken": "%s"
            }
            """.formatted(providerToken);
    }

    private String string(String json, String prefix) {
        int start = json.indexOf(prefix) + prefix.length();

        return json.substring(start, json.indexOf('"', start));
    }

}
