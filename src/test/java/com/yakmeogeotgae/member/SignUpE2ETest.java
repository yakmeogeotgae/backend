package com.yakmeogeotgae.member;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.member.presentation.dto.SignUpResponse;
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
import org.springframework.test.json.JsonContent;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

/** 가입 한 번을 요청부터 DB까지 잇는 시나리오와, 토큰이 저장되거나 로그에 남지 않는지 확인한다. 카카오는 fake다. */
@E2ETest
@ExtendWith(OutputCaptureExtension.class)
class SignUpE2ETest {

    private static final String KAKAO_TOKEN = "KAKAO-SECRET-TOKEN-0001";

    private final RestTestClient client;
    private final JdbcTemplate jdbcTemplate;
    private final RefreshTokenRepository refreshTokenRepository;
    private final FakeSocialTokenClients providers;
    private final ObjectMapper objectMapper;

    SignUpE2ETest(
        @LocalServerPort int port,
        JdbcTemplate jdbcTemplate,
        RefreshTokenRepository refreshTokenRepository,
        FakeSocialTokenClients providers,
        ObjectMapper objectMapper
    ) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
        this.jdbcTemplate = jdbcTemplate;
        this.refreshTokenRepository = refreshTokenRepository;
        this.providers = providers;
        this.objectMapper = objectMapper;
    }

    @BeforeEach
    void confirmToken() {
        providers.kakao().confirm(KAKAO_TOKEN, "98765");
    }

    @Covers({"15:AC-1", "15:AC-18"})
    @Test
    void 카카오로_가입하면_회원이_생기고_서버_토큰으로_저장된_리프레시_토큰을_가리킨다() {
        String body = signUp("콩이   누나", 201);

        assertThat(new JsonContent(body)).extractingPath("$.data.member.nickname").isEqualTo("콩이 누나");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM member", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM social_account", Integer.class)).isEqualTo(1);
        RefreshToken refreshToken = refreshTokenRepository.findAll().getFirst();
        assertThat(refreshToken.getRefreshTokenHash())
            .isEqualTo(TokenHasher.hash(dataOf(objectMapper, body, SignUpResponse.class).refreshToken()));
    }

    @Covers("15:AC-19")
    @Test
    void 카카오_토큰은_어디에도_저장하지_않는다() {
        signUp("콩이 누나", 201);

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
        String body = signUp("콩이 누나", 201);
        SignUpResponse tokens = dataOf(objectMapper, body, SignUpResponse.class);
        String accessToken = tokens.accessToken();
        String refreshToken = tokens.refreshToken();

        // 이미 가입(409), 입력 거절(400), 카카오의 거절(401), 카카오의 장애(503)
        signUp("콩이 누나", 409);
        signUpWith("""
            {"provider": "KAKAO", "providerToken": "%s", "nickname": "ㅋㅋ", "profileIcon": "ICON_1",
             "termsAgreed": true, "privacyAgreed": true, "ageConfirmed": true}
            """.formatted(KAKAO_TOKEN), 400);
        providers.kakao().fail(ErrorCode.DEFAULT_UNAUTHENTICATED);
        signUp("콩이 누나", 401);
        providers.kakao().fail(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
        signUp("콩이 누나", 503);

        assertThat(output.getAll()).contains("[GlobalExceptionHandler] 예외 응답 - code=AUTH_PROVIDER_UNAVAILABLE");
        assertThat(output.getAll())
            .doesNotContain(KAKAO_TOKEN)
            .doesNotContain(accessToken)
            .doesNotContain(refreshToken);
    }

    private String signUp(String nickname, int expectedStatus) {
        var request = signUpRequest()
            .providerToken(KAKAO_TOKEN)
            .nickname(nickname)
            .create();

        return signUpWith(objectMapper.writeValueAsString(request), expectedStatus);
    }

    private String signUpWith(String body, int expectedStatus) {
        return client.post()
            .uri("/v1/members")
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectStatus()
            .isEqualTo(expectedStatus)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

}
