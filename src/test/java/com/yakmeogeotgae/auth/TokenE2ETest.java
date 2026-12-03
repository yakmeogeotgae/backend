package com.yakmeogeotgae.auth;

import static org.assertj.core.api.Assertions.assertThat;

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

/** 로그인한 기기가 토큰을 재발급받고 로그아웃하는 시나리오를 요청부터 DB까지 잇고, 토큰이 로그에 남지 않는지 확인한다. 카카오는 fake다. */
@E2ETest
@ExtendWith(OutputCaptureExtension.class)
@RequiredArgsConstructor
class TokenE2ETest {

    private static final String KAKAO_TOKEN = "KAKAO-SECRET-TOKEN-0001";

    private final FakeSocialTokenClients providers;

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
        String signUp = post("/v1/members", signUpRequest(), 201);

        String reissued = post("/v1/auth/reissue", tokenRequest(string(signUp, "refreshToken")), 200);
        findMyInfo(string(reissued, "accessToken"));
        post("/v1/auth/logout", tokenRequest(string(reissued, "refreshToken")), 200);

        post("/v1/auth/reissue", tokenRequest(string(reissued, "refreshToken")), 401);
        findMyInfo(string(reissued, "accessToken"));
    }

    @Covers("17:AC-14")
    @Test
    void 재발급과_로그아웃의_성공과_거절은_토큰의_원문을_로그에_남기지_않는다(CapturedOutput output) {
        String signUp = post("/v1/members", signUpRequest(), 201);
        String first = string(signUp, "refreshToken");
        String reissued = post("/v1/auth/reissue", tokenRequest(first), 200);
        String second = string(reissued, "refreshToken");

        // 교체한 토큰(401), 액세스 토큰(401), 깨진 본문(400), 타입이 다른 본문(400)
        post("/v1/auth/reissue", tokenRequest(first), 401);
        post("/v1/auth/reissue", tokenRequest(string(reissued, "accessToken")), 401);
        post("/v1/auth/reissue", "{\"refreshToken\": \"%s\"".formatted(second), 400);
        post("/v1/auth/reissue", "{\"refreshToken\": [\"%s\"]}".formatted(second), 400);
        post("/v1/auth/logout", "{\"refreshToken\": \"%s\"".formatted(second), 400);
        post("/v1/auth/logout", tokenRequest(second), 200);
        post("/v1/auth/logout", tokenRequest(second), 200);
        post("/v1/auth/reissue", tokenRequest(second), 401);

        assertThat(output.getAll()).contains("[AuthService] 토큰 재발급 - memberId=")
            .contains("[RefreshTokenManager] 로그아웃 - memberId=")
            .contains("[GlobalExceptionHandler] 예외 응답 - code=DEFAULT_UNAUTHENTICATED");
        assertThat(output.getAll())
            .doesNotContain(first)
            .doesNotContain(second)
            .doesNotContain(string(signUp, "accessToken"))
            .doesNotContain(string(reissued, "accessToken"));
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

    private String tokenRequest(String refreshToken) {
        return """
            {"refreshToken": "%s"}
            """.formatted(refreshToken);
    }

    private String string(String json, String field) {
        String prefix = "\"" + field + "\":\"";
        int start = json.indexOf(prefix) + prefix.length();

        return json.substring(start, json.indexOf('"', start));
    }

}
