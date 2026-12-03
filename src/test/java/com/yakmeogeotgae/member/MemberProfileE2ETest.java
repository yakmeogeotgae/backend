package com.yakmeogeotgae.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeKakaoServer;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

/** 가입한 회원이 닉네임과 프로필 아이콘을 바꾸고 내 정보에서 확인하는 시나리오다. 카카오는 가짜 서버다. */
@E2ETest
class MemberProfileE2ETest {

    private static final FakeKakaoServer KAKAO = new FakeKakaoServer();

    private final RestTestClient client;

    MemberProfileE2ETest(@LocalServerPort int port) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
    }

    @DynamicPropertySource
    static void kakaoProperties(DynamicPropertyRegistry registry) {
        registry.add("kakao.api-base-url", KAKAO::baseUrl);
    }

    @AfterAll
    static void stopKakao() {
        KAKAO.close();
    }

    @Covers({"18:AC-1", "18:AC-9"})
    @Test
    void 바꾼_닉네임과_프로필_아이콘은_내_정보에_보이고_거절된_변경_뒤에도_그대로다() {
        String authorization = "Bearer " + signUp();

        update(authorization, """
            {"nickname": "누나", "profileIcon": "ICON_2"}
            """, 200);
        String changed = findMyInfo(authorization);
        update(authorization, """
            {"nickname": "형!", "profileIcon": "ICON_3"}
            """, 400);
        String afterRejection = findMyInfo(authorization);

        assertThat(changed).contains("\"nickname\":\"누나\"").contains("\"profileIcon\":\"ICON_2\"");
        assertThat(afterRejection).isEqualTo(changed);
    }

    private String signUp() {
        KAKAO.respond(200, FakeKakaoServer.tokenInfo(98765L, 12345L));
        String body = client.post()
            .uri("/v1/members")
            .contentType(MediaType.APPLICATION_JSON)
            .body("""
                {
                  "provider": "KAKAO",
                  "providerToken": "kakao-token-1",
                  "nickname": "콩이 누나",
                  "profileIcon": "ICON_1",
                  "termsAgreed": true,
                  "privacyAgreed": true,
                  "ageConfirmed": true
                }
                """)
            .exchange()
            .expectStatus()
            .isEqualTo(201)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
        String prefix = "\"accessToken\":\"";
        int start = body.indexOf(prefix) + prefix.length();

        return body.substring(start, body.indexOf('"', start));
    }

    private void update(String authorization, String body, int expectedStatus) {
        client.patch()
            .uri("/v1/members/me")
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectStatus()
            .isEqualTo(expectedStatus);
    }

    private String findMyInfo(String authorization) {
        return client.get()
            .uri("/v1/members/me")
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .exchange()
            .expectStatus()
            .isEqualTo(200)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

}
