package com.yakmeogeotgae.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeKakaoServer;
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

/** 가입 한 번을 요청부터 DB까지 잇는 시나리오와, 토큰이 저장되거나 로그에 남지 않는지 확인한다. 카카오는 가짜 서버다. */
@E2ETest
@ExtendWith(OutputCaptureExtension.class)
class SignUpE2ETest {

    private static final String KAKAO_TOKEN = "KAKAO-SECRET-TOKEN-0001";
    private static final FakeKakaoServer KAKAO = new FakeKakaoServer();

    private final RestTestClient client;
    private final JdbcTemplate jdbcTemplate;
    private final RefreshTokenRepository refreshTokenRepository;

    SignUpE2ETest(@LocalServerPort int port, JdbcTemplate jdbcTemplate, RefreshTokenRepository refreshTokenRepository) {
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
    }

    @Covers({"15:AC-1", "15:AC-18"})
    @Test
    void 카카오로_가입하면_회원이_생기고_서버_토큰으로_저장된_리프레시_토큰을_가리킨다() {
        KAKAO.respond(200, FakeKakaoServer.tokenInfo(98765L, 12345L));

        String body = signUp(request("콩이   누나", "ICON_3", true), 201);

        assertThat(string(body, "\"nickname\":\"")).isEqualTo("콩이 누나");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM member", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM social_account", Integer.class)).isEqualTo(1);
        RefreshToken refreshToken = refreshTokenRepository.findAll().getFirst();
        assertThat(refreshToken.getRefreshTokenHash()).isEqualTo(TokenHasher.hash(string(body, "\"refreshToken\":\"")));
    }

    @Covers("15:AC-19")
    @Test
    void 카카오_토큰은_어디에도_저장하지_않는다() {
        signUp(request("콩이 누나", "ICON_1", true), 201);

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

    @Covers("15:AC-19")
    @Test
    void 가입의_성공과_거절은_카카오_토큰과_서버_토큰의_원문을_로그에_남기지_않는다(CapturedOutput output) {
        String body = signUp(request("콩이 누나", "ICON_1", true), 201);
        String accessToken = string(body, "\"accessToken\":\"");
        String refreshToken = string(body, "\"refreshToken\":\"");

        // 이미 가입(409), 입력 거절(400), 카카오의 거절(401), 카카오의 장애(503)
        signUp(request("콩이 누나", "ICON_1", true), 409);
        signUp(request("ㅋㅋ", "ICON_1", true), 400);
        KAKAO.respond(401, "{\"msg\":\"invalid\",\"code\":-401}");
        signUp(request("콩이 누나", "ICON_1", true), 401);
        KAKAO.respond(500, "{}");
        signUp(request("콩이 누나", "ICON_1", true), 503);

        assertThat(output.getAll()).contains("[GlobalExceptionHandler] 예외 응답 - code=AUTH_PROVIDER_UNAVAILABLE");
        assertThat(output.getAll())
            .doesNotContain(KAKAO_TOKEN)
            .doesNotContain(accessToken)
            .doesNotContain(refreshToken);
    }

    @Covers("15:AC-22")
    @Test
    void 헤더에_쓸_수_없는_문자가_든_카카오_토큰은_거절하고_로그에_원문을_남기지_않는다(CapturedOutput output) {
        String token = "SECRET-한글-TOKEN-0002";

        signUp(request("콩이 누나", "ICON_1", true).replace(KAKAO_TOKEN, token), 401);

        assertThat(KAKAO.receivedAuthorizations()).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM member", Integer.class)).isZero();
        assertThat(output.getAll()).contains("[GlobalExceptionHandler] 예외 응답 - code=DEFAULT_UNAUTHENTICATED")
            .doesNotContain(token);
    }

    private String signUp(String requestBody, int expectedStatus) {
        return client.post()
            .uri("/v1/members")
            .contentType(MediaType.APPLICATION_JSON)
            .body(requestBody)
            .exchange()
            .expectStatus()
            .isEqualTo(expectedStatus)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    private String request(String nickname, String icon, boolean agreed) {
        return """
            {
              "provider": "KAKAO",
              "providerToken": "%s",
              "nickname": "%s",
              "profileIcon": "%s",
              "termsAgreed": %b,
              "privacyAgreed": %b,
              "ageConfirmed": %b
            }
            """.formatted(KAKAO_TOKEN, nickname, icon, agreed, agreed, agreed);
    }

    private String string(String json, String prefix) {
        int start = json.indexOf(prefix) + prefix.length();

        return json.substring(start, json.indexOf('"', start));
    }

}
