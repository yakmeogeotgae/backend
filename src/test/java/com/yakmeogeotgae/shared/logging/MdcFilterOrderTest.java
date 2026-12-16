package com.yakmeogeotgae.shared.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;

/** MockMvc는 필터의 순서와 관계없이 보안 필터를 뒤에 붙여, 실제 서버로 확인한다. */
@E2ETest
@ExtendWith(OutputCaptureExtension.class)
class MdcFilterOrderTest {

    private final RestTestClient client;

    MdcFilterOrderTest(@LocalServerPort int port) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
    }

    @Covers("202:AC-7")
    @Test
    void 액세스_토큰을_거절한_로그에도_추적_id가_보인다(CapturedOutput output) {
        client.get()
            .uri("/v1/members/me")
            .header(HttpHeaders.AUTHORIZATION, "Bearer garbage")
            .exchange()
            .expectStatus()
            .isUnauthorized();

        assertThat(output.getOut().lines())
            .filteredOn(line -> line.contains("액세스 토큰 거절"))
            .singleElement(STRING)
            .doesNotContain("[SYSTEM]");
    }

}
