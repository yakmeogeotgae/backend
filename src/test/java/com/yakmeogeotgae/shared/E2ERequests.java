package com.yakmeogeotgae.shared;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

public final class E2ERequests {

    private final RestTestClient client;
    private final ObjectMapper objectMapper;

    public E2ERequests(int port, ObjectMapper objectMapper) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
        this.objectMapper = objectMapper;
    }

    /** 액세스 토큰과 본문이 {@code null}이면 싣지 않는다. */
    public String send(HttpMethod method, String path, String accessToken, String body, int expectedStatus) {
        RestTestClient.RequestBodySpec spec = client.method(method).uri(path);
        if (accessToken != null) {
            spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        }
        RestTestClient.RequestHeadersSpec<?> request = spec;
        if (body != null) {
            request = spec.contentType(MediaType.APPLICATION_JSON).body(body);
        }

        return request.exchange()
            .expectStatus()
            .isEqualTo(expectedStatus)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    public String json(Object request) {
        return objectMapper.writeValueAsString(request);
    }

}
