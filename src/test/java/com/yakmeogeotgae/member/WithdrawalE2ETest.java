package com.yakmeogeotgae.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

/** 가입한 회원이 탈퇴하고 같은 소셜 계정으로 다시 가입하는 시나리오다. 카카오는 fake다. */
@E2ETest
@RequiredArgsConstructor
class WithdrawalE2ETest {

    private static final String KAKAO_TOKEN = "kakao-token-1";
    private static final String SIGN_UP_REQUEST = """
        {
          "provider": "KAKAO",
          "providerToken": "kakao-token-1",
          "nickname": "콩이 누나",
          "profileIcon": "ICON_1",
          "termsAgreed": true,
          "privacyAgreed": true,
          "ageConfirmed": true
        }
        """;
    private static final String LOGIN_REQUEST = """
        {"provider": "KAKAO", "providerToken": "kakao-token-1"}
        """;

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

    @Covers({"20:AC-1", "20:AC-5", "20:AC-6", "20:AC-7"})
    @Test
    void 탈퇴한_회원은_재발급도_로그인도_못_하고_다시_가입하면_새_회원이_된다() {
        String first = post("/v1/members", SIGN_UP_REQUEST, 201);
        String accessToken = string(first, "accessToken");

        send(HttpMethod.DELETE, "/v1/members/me", accessToken, 200);

        send(HttpMethod.GET, "/v1/members/me", accessToken, 404);
        post("/v1/auth/reissue", "{\"refreshToken\": \"%s\"}".formatted(string(first, "refreshToken")), 401);
        post("/v1/auth/login", LOGIN_REQUEST, 404);
        String second = post("/v1/members", SIGN_UP_REQUEST, 201);
        assertThat(string(second, "id")).isNotEqualTo(string(first, "id"));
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

    private String string(String json, String field) {
        String prefix = "\"" + field + "\":\"";
        int start = json.indexOf(prefix) + prefix.length();

        return json.substring(start, json.indexOf('"', start));
    }

}
