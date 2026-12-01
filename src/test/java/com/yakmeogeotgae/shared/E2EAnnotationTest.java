package com.yakmeogeotgae.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

/** E2E 테스트의 어노테이션이 실제 서버를 띄우는지 확인한다. */
@E2ETest
class E2EAnnotationTest {

    @LocalServerPort
    private int port;

    @Covers("AC-8")
    @Test
    void 띄운_서버에_없는_경로를_요청하면_찾을_수_없다고_응답한다() throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v1/unknown"))
            .build();

        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());

            assertThat(response.statusCode()).isEqualTo(404);
        }
    }

}
