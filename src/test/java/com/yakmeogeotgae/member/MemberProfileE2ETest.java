package com.yakmeogeotgae.member;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.presentation.dto.MemberUpdateRequest;
import com.yakmeogeotgae.member.presentation.dto.SignUpResponse;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonContent;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

/** 가입한 회원이 닉네임과 프로필 아이콘을 바꾸고 내 정보에서 확인하는 시나리오다. 카카오는 fake다. */
@E2ETest
class MemberProfileE2ETest {

    private final RestTestClient client;
    private final FakeSocialTokenClients providers;
    private final ObjectMapper objectMapper;

    MemberProfileE2ETest(
        @LocalServerPort int port,
        FakeSocialTokenClients providers,
        ObjectMapper objectMapper
    ) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
        this.providers = providers;
        this.objectMapper = objectMapper;
    }

    @Covers({"18:AC-1", "18:AC-9"})
    @Test
    void 바꾼_닉네임과_프로필_아이콘은_내_정보에_보이고_거절된_변경_뒤에도_그대로다() {
        var authorization = "Bearer " + signUp();

        var request = new MemberUpdateRequest("누나", ProfileIcon.ICON_2);

        update(authorization, objectMapper.writeValueAsString(request), 200);
        String changed = findMyInfo(authorization);
        update(authorization, """
            {"nickname": "형!", "profileIcon": "ICON_3"}
            """, 400);
        String afterRejection = findMyInfo(authorization);

        assertThat(new JsonContent(changed))
            .hasPathSatisfying("$.data.nickname", v -> v.assertThat().isEqualTo("누나"))
            .hasPathSatisfying("$.data.profileIcon", v -> v.assertThat().isEqualTo("ICON_2"));
        assertThat(afterRejection).isEqualTo(changed);
    }

    private String signUp() {
        providers.kakao().confirm("kakao-token-1", "98765");
        var request = signUpRequest()
            .providerToken("kakao-token-1")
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
