package com.yakmeogeotgae.shared.config;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;

@E2ETest
class ApiDocsTest {

    private final RestTestClient client;

    ApiDocsTest(@LocalServerPort int port) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
    }

    @Covers("10:AC-18")
    @ParameterizedTest
    @ValueSource(strings = {
        "/v3/api-docs", "/swagger-ui.html", "/swagger-ui/index.html", "/webjars/swagger-ui/index.html"})
    void 켜는_설정이_없으면_API_문서는_열리지_않는다(String path) {
        client.get().uri(path).exchange().expectStatus().isNotFound();
    }

    @Covers("16:AC-8")
    @ParameterizedTest
    @ValueSource(strings = {
        "/v3/api-docs", "/swagger-ui.html", "/swagger-ui/index.html", "/webjars/swagger-ui/index.html"})
    void API_문서_경로는_유효하지_않은_토큰이_붙어도_인증을_요구하지_않는다(String path) {
        client.get()
            .uri(path)
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
            .exchange()
            .expectStatus()
            .isNotFound();
    }

}
