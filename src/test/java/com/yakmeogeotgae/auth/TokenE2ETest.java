package com.yakmeogeotgae.auth;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.presentation.dto.AuthLogoutRequest;
import com.yakmeogeotgae.auth.presentation.dto.AuthReissueRequest;
import com.yakmeogeotgae.auth.presentation.dto.ReissueResponse;
import com.yakmeogeotgae.member.presentation.dto.SignUpResponse;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

/** 로그인한 기기가 토큰을 재발급받고 로그아웃하는 시나리오를 요청부터 DB까지 잇고, 토큰이 로그에 남지 않는지 확인한다. 카카오는 fake다. */
@E2ETest
@ExtendWith(OutputCaptureExtension.class)
@RequiredArgsConstructor
class TokenE2ETest {

    private static final String KAKAO_TOKEN = "KAKAO-SECRET-TOKEN-0001";

    private final FakeSocialTokenClients providers;
    private final ObjectMapper objectMapper;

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

    @Covers({"17:AC-1", "17:AC-6", "17:AC-9"})
    @Test
    void 로그인한_기기가_토큰을_재발급받고_로그아웃하면_다시_재발급받지_못하지만_액세스_토큰은_통과한다() {
        String signUp = post("/v1/members", signUpBody(), 201);

        String signUpRefreshToken = dataOf(objectMapper, signUp, SignUpResponse.class).refreshToken();

        String body = post("/v1/auth/reissue", reissueRequest(signUpRefreshToken), 200);
        ReissueResponse reissued = dataOf(objectMapper, body, ReissueResponse.class);
        findMyInfo(reissued.accessToken());
        post("/v1/auth/logout", logoutRequest(reissued.refreshToken()), 200);

        post("/v1/auth/reissue", reissueRequest(reissued.refreshToken()), 401);
        findMyInfo(reissued.accessToken());
    }

    @Covers("17:AC-14")
    @Test
    void 재발급과_로그아웃의_성공과_거절은_토큰의_원문을_로그에_남기지_않는다(CapturedOutput output) {
        String signUp = post("/v1/members", signUpBody(), 201);
        SignUpResponse signedUp = dataOf(objectMapper, signUp, SignUpResponse.class);
        String first = signedUp.refreshToken();
        String body = post("/v1/auth/reissue", reissueRequest(first), 200);
        ReissueResponse reissued = dataOf(objectMapper, body, ReissueResponse.class);
        String second = reissued.refreshToken();

        // 교체한 토큰(401), 액세스 토큰(401), 깨진 본문(400), 타입이 다른 본문(400)
        post("/v1/auth/reissue", reissueRequest(first), 401);
        post("/v1/auth/reissue", reissueRequest(reissued.accessToken()), 401);
        post("/v1/auth/reissue", "{\"refreshToken\": \"%s\"".formatted(second), 400);
        post("/v1/auth/reissue", "{\"refreshToken\": [\"%s\"]}".formatted(second), 400);
        post("/v1/auth/logout", "{\"refreshToken\": \"%s\"".formatted(second), 400);
        post("/v1/auth/logout", logoutRequest(second), 200);
        post("/v1/auth/logout", logoutRequest(second), 200);
        post("/v1/auth/reissue", reissueRequest(second), 401);

        assertThat(output.getAll()).contains("[AuthService] 토큰 재발급 - memberId=")
            .contains("[RefreshTokenManager] 로그아웃 - memberId=")
            .contains("[GlobalExceptionHandler] 예외 응답 - code=DEFAULT_UNAUTHENTICATED");
        assertThat(output.getAll())
            .doesNotContain(first)
            .doesNotContain(second)
            .doesNotContain(signedUp.accessToken())
            .doesNotContain(reissued.accessToken());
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

    private void findMyInfo(String accessToken) {
        client.get()
            .uri("/v1/members/me")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .exchange()
            .expectStatus()
            .isOk();
    }

    private String signUpBody() {
        var request = signUpRequest()
            .providerToken(KAKAO_TOKEN)
            .create();

        return objectMapper.writeValueAsString(request);
    }

    private String reissueRequest(String refreshToken) {
        return objectMapper.writeValueAsString(new AuthReissueRequest(refreshToken));
    }

    private String logoutRequest(String refreshToken) {
        return objectMapper.writeValueAsString(new AuthLogoutRequest(refreshToken));
    }

}
