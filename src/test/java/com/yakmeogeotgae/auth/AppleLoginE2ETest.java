package com.yakmeogeotgae.auth;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.auth.presentation.dto.AuthLoginRequest;
import com.yakmeogeotgae.auth.presentation.dto.LoginResponse;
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
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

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
    private final ObjectMapper objectMapper;

    AppleLoginE2ETest(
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
    void confirmTokens() {
        providers.apple().confirm(SIGN_UP_TOKEN, APPLE_MEMBER_ID);
        providers.apple().confirm(LOGIN_TOKEN, APPLE_MEMBER_ID);
        providers.kakao().confirm(KAKAO_TOKEN, "98765");
    }

    @Covers({"19:AC-1", "19:AC-2"})
    @Test
    void Apple로_가입한_뒤_다시_로그인하면_같은_회원의_리프레시_토큰이_하나_더_생긴다() {
        String signUpBody = post("/v1/members", signUpBody(SocialProvider.APPLE, SIGN_UP_TOKEN), 201);

        String loginBody = post("/v1/auth/login", loginRequest(SocialProvider.APPLE, LOGIN_TOKEN), 200);

        assertThat(count("member")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT provider FROM social_account", String.class)).isEqualTo("APPLE");
        assertThat(jdbcTemplate.queryForObject("SELECT provider_member_id FROM social_account", String.class))
            .isEqualTo(APPLE_MEMBER_ID);
        assertThat(memberOf(dataOf(objectMapper, loginBody, LoginResponse.class).refreshToken()))
            .isEqualTo(memberOf(dataOf(objectMapper, signUpBody, SignUpResponse.class).refreshToken()));
    }

    @Covers("19:AC-3")
    @Test
    void 카카오와_Apple로_각각_가입한_사람은_로그인한_계정의_회원으로_들어간다() {
        String kakaoSignUp = post("/v1/members", signUpBody(SocialProvider.KAKAO, KAKAO_TOKEN), 201);
        String appleSignUp = post("/v1/members", signUpBody(SocialProvider.APPLE, SIGN_UP_TOKEN), 201);
        Long kakaoMemberId = memberOf(dataOf(objectMapper, kakaoSignUp, SignUpResponse.class).refreshToken());
        Long appleMemberId = memberOf(dataOf(objectMapper, appleSignUp, SignUpResponse.class).refreshToken());

        String appleLogin = post("/v1/auth/login", loginRequest(SocialProvider.APPLE, LOGIN_TOKEN), 200);
        String kakaoLogin = post("/v1/auth/login", loginRequest(SocialProvider.KAKAO, KAKAO_TOKEN), 200);

        assertThat(kakaoMemberId).isNotEqualTo(appleMemberId);
        assertThat(count("member")).isEqualTo(2);
        assertThat(memberOf(dataOf(objectMapper, appleLogin, LoginResponse.class).refreshToken()))
            .isEqualTo(appleMemberId);
        assertThat(memberOf(dataOf(objectMapper, kakaoLogin, LoginResponse.class).refreshToken()))
            .isEqualTo(kakaoMemberId);
    }

    @Covers("19:AC-7")
    @Test
    void Apple로_가입하고_로그인해도_ID_토큰은_어디에도_저장하지_않는다() {
        post("/v1/members", signUpBody(SocialProvider.APPLE, SIGN_UP_TOKEN), 201);
        post("/v1/auth/login", loginRequest(SocialProvider.APPLE, LOGIN_TOKEN), 200);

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
        String signUpBody = post("/v1/members", signUpBody(SocialProvider.APPLE, SIGN_UP_TOKEN), 201);
        String loginBody = post("/v1/auth/login", loginRequest(SocialProvider.APPLE, LOGIN_TOKEN), 200);

        // 이미 가입함(409), 가입하지 않은 계정(404), Apple의 거절(401), Apple의 장애(503)
        post("/v1/members", signUpBody(SocialProvider.APPLE, LOGIN_TOKEN), 409);
        var strangerToken = "APPLE-SECRET-ID-TOKEN-STRANGER";
        providers.apple().confirm(strangerToken, "001234.stranger.0001");
        post("/v1/auth/login", loginRequest(SocialProvider.APPLE, strangerToken), 404);
        providers.apple().fail(ErrorCode.DEFAULT_UNAUTHENTICATED);
        post("/v1/auth/login", loginRequest(SocialProvider.APPLE, LOGIN_TOKEN), 401);
        providers.apple().fail(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
        post("/v1/auth/login", loginRequest(SocialProvider.APPLE, LOGIN_TOKEN), 503);

        assertThat(output.getAll()).contains("[MemberService] 가입 - memberId=")
            .contains("provider=APPLE")
            .contains("[GlobalExceptionHandler] 예외 응답 - code=AUTH_PROVIDER_UNAVAILABLE");
        SignUpResponse signUp = dataOf(objectMapper, signUpBody, SignUpResponse.class);
        LoginResponse login = dataOf(objectMapper, loginBody, LoginResponse.class);
        assertThat(output.getAll())
            .doesNotContain(SIGN_UP_TOKEN)
            .doesNotContain(LOGIN_TOKEN)
            .doesNotContain(strangerToken)
            .doesNotContain(signUp.accessToken())
            .doesNotContain(signUp.refreshToken())
            .doesNotContain(login.accessToken())
            .doesNotContain(login.refreshToken());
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

    private String signUpBody(SocialProvider provider, String providerToken) {
        var request = signUpRequest()
            .provider(provider)
            .providerToken(providerToken)
            .create();

        return objectMapper.writeValueAsString(request);
    }

    private String loginRequest(SocialProvider provider, String providerToken) {
        return objectMapper.writeValueAsString(new AuthLoginRequest(provider, providerToken));
    }

}
