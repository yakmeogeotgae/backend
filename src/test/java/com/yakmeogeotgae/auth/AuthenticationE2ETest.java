package com.yakmeogeotgae.auth;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.implement.JwtProperties;
import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.member.presentation.dto.SignUpResponse;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonContent;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

/** 가입으로 받은 토큰으로 내 정보를 조회하는 시나리오와, 인증을 거절할 때 로그에 토큰이 남지 않는지 확인한다. 카카오는 fake다. */
@E2ETest
@ExtendWith(OutputCaptureExtension.class)
class AuthenticationE2ETest {

    private static final String KAKAO_TOKEN = "KAKAO-SECRET-TOKEN-0003";

    private final RestTestClient client;
    private final JwtProperties jwtProperties;
    private final MemberRepository memberRepository;
    private final FakeSocialTokenClients providers;
    private final ObjectMapper objectMapper;

    AuthenticationE2ETest(
        @LocalServerPort int port,
        JwtProperties jwtProperties,
        MemberRepository memberRepository,
        FakeSocialTokenClients providers,
        ObjectMapper objectMapper
    ) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
        this.jwtProperties = jwtProperties;
        this.memberRepository = memberRepository;
        this.providers = providers;
        this.objectMapper = objectMapper;
    }

    @Covers("16:AC-1")
    @Test
    void 가입으로_받은_액세스_토큰으로_내_정보를_조회하면_가입한_닉네임과_프로필_아이콘이_보인다() {
        String accessToken = signUp();

        String body = findMyInfo("Bearer " + accessToken, 200);

        assertThat(new JsonContent(body))
            .hasPathSatisfying("$.data.nickname", v -> v.assertThat().isEqualTo("콩이 누나"))
            .hasPathSatisfying("$.data.profileIcon", v -> v.assertThat().isEqualTo("ICON_3"));
    }

    @Covers({"16:AC-2", "16:AC-4", "16:AC-5", "16:AC-6", "16:AC-7", "16:AC-9"})
    @Test
    void 인증을_거절하거나_성공할_때_요청한_토큰의_원문은_로그와_응답에_남지_않는다(CapturedOutput output) {
        String accessToken = signUp();
        String refreshToken = refreshTokenOf();
        String expiredToken = tokenIssuerAt(Instant.parse("2020-01-01T00:00:00Z")).issueAccessToken(1L, 1L);
        var garbage = "garbage.SECRET-TOKEN.0004";

        String success = findMyInfo("Bearer " + accessToken, 200);
        String noHeader = findMyInfo(null, 401);
        String malformed = findMyInfo("Bearer " + garbage, 401);
        String expired = findMyInfo("Bearer " + expiredToken, 401);
        String refresh = findMyInfo("Bearer " + refreshToken, 401);
        deleteMember();
        String deletedMember = findMyInfo("Bearer " + accessToken, 404);

        assertThat(output.getAll()).contains("[AccessTokenAuthenticationFilter] 액세스 토큰 거절 - path=/v1/members/me")
            .doesNotContain(accessToken)
            .doesNotContain(refreshToken)
            .doesNotContain(expiredToken)
            .doesNotContain(garbage);
        var tokens = List.of(accessToken, refreshToken, expiredToken, garbage);
        assertThat(List.of(success, noHeader, malformed, expired, refresh, deletedMember))
            .allSatisfy(body -> assertThat(body).doesNotContain(tokens));
        // 거절의 사유와 관계없이 응답이 같다. 내부 예외의 메시지가 실리지 않는다.
        assertThat(noHeader).isEqualTo(
            "{\"result\":\"ERROR\",\"data\":null,\"error\":{\"status\":401,\"code\":\"DEFAULT_UNAUTHENTICATED\","
                + "\"message\":\"로그인이 필요합니다.\",\"data\":null}}"
        );
        assertThat(List.of(malformed, expired, refresh)).containsOnly(noHeader);
        assertThat(new JsonContent(deletedMember)).extractingPath("$.error.code").isEqualTo("DEFAULT_NOT_FOUND");
    }

    private String signUp() {
        providers.kakao().confirm(KAKAO_TOKEN, "98765");
        var request = signUpRequest()
            .providerToken(KAKAO_TOKEN)
            .nickname("콩이 누나")
            .profileIcon(ProfileIcon.ICON_3)
            .create();
        String body = client.post()
            .uri("/v1/members")
            .contentType(MediaType.APPLICATION_JSON)
            .body(objectMapper.writeValueAsString(request))
            .exchange()
            .expectStatus()
            .isEqualTo(201)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        return dataOf(objectMapper, body, SignUpResponse.class).accessToken();
    }

    private String findMyInfo(String authorization, int expectedStatus) {
        RestTestClient.RequestHeadersSpec<?> request = client.get().uri("/v1/members/me");

        if (authorization != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, authorization);
        }

        return request.exchange()
            .expectStatus()
            .isEqualTo(expectedStatus)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    private void deleteMember() {
        Member member = memberRepository.findAll().getFirst();

        member.delete(LocalDateTime.of(2026, 12, 2, 9, 0));
        memberRepository.saveAndFlush(member);
    }

    /** 가입 응답의 리프레시 토큰을 쓰지 않고, 같은 서명으로 발급한 리프레시 토큰을 만든다. 액세스 토큰 자리에 보내는 것이 목적이다. */
    private String refreshTokenOf() {
        return tokenIssuerAt(Instant.now()).issueRefreshToken(memberRepository.findAll().getFirst().getId());
    }

    private TokenIssuer tokenIssuerAt(Instant now) {
        return new TokenIssuer(jwtProperties, Clock.fixed(now, ZoneId.of("Asia/Seoul")));
    }

}
