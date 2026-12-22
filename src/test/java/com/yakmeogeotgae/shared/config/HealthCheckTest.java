package com.yakmeogeotgae.shared.config;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.shared.E2ETest;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;

@E2ETest
class HealthCheckTest {

    private final RestTestClient client;
    private final TokenIssuer tokenIssuer;

    HealthCheckTest(@LocalServerPort int port, TokenIssuer tokenIssuer) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
        this.tokenIssuer = tokenIssuer;
    }

    @Test
    void 로그인_없이_상태를_확인하면_정상이라는_상태만_받는다() {
        client.get()
            .uri("/actuator/health")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .json("{\"status\": \"UP\"}", JsonCompareMode.STRICT);
    }

    @Test
    void 로그인_없이_지표를_부르면_지표를_받는다() {
        client.get()
            .uri("/actuator/prometheus")
            .exchange()
            .expectStatus()
            .isOk();
    }

    @Test
    void 로그인_없이_상태_확인의_하위_경로를_부르면_로그인이_필요하다고_거절한다() {
        client.get()
            .uri("/actuator/health/db")
            .exchange()
            .expectStatus()
            .isUnauthorized();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator", "/actuator/env", "/actuator/health/liveness", "/actuator/health/db"})
    void 로그인한_회원이_상태_확인이_아닌_항목을_부르면_없다고_답한다(String path) {
        String accessToken = tokenIssuer.issueAccessToken(7L, LocalDateTime.now());

        client.get()
            .uri(path)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .exchange()
            .expectStatus()
            .isNotFound();
    }

}
