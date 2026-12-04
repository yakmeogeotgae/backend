package com.yakmeogeotgae.family;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

/** 가입한 회원이 가족을 만들고 내 가족 목록에서 확인하는 시나리오와, 만든 가족의 초대 코드를 만들고 보는 시나리오다. 카카오는 fake다. */
@E2ETest
class FamilyE2ETest {

    private final RestTestClient client;
    private final FakeSocialTokenClients providers;

    FamilyE2ETest(@LocalServerPort int port, FakeSocialTokenClients providers) {
        this.client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
        this.providers = providers;
    }

    @Covers({"58:AC-1", "58:AC-7", "58:AC-10"})
    @Test
    void 가입한_회원은_빈_목록에서_시작해_만든_가족_둘을_가족장으로_본다() {
        String authorization = "Bearer " + signUp();
        String before = findFamilies(authorization);

        create(authorization, "우리 가족");
        create(authorization, "본가");
        String after = findFamilies(authorization);

        assertThat(before).contains("\"data\":[]");
        assertThat(after).contains("\"name\":\"우리 가족\"")
            .contains("\"name\":\"본가\"")
            .doesNotContain("\"leader\":false");
    }

    @Covers({"60:AC-1", "60:AC-2", "60:AC-3", "60:AC-5"})
    @Test
    void 가족장은_빈_목록에서_시작해_만든_코드를_보고_다시_만들면_새_코드_하나만_본다() {
        String authorization = "Bearer " + signUp();
        String familyId = valueOf(create(authorization, "우리 가족"), "id");
        String before = findInviteCodes(authorization, familyId);

        String issued = valueOf(issueInviteCode(authorization, familyId), "code");
        String afterIssue = findInviteCodes(authorization, familyId);
        String reissued = valueOf(issueInviteCode(authorization, familyId), "code");
        String afterReissue = findInviteCodes(authorization, familyId);

        assertThat(before).contains("\"data\":[]");
        assertThat(issued).matches("[A-Z0-9]{6}");
        assertThat(afterIssue).containsOnlyOnce("\"code\":")
            .contains("\"code\":\"%s\"".formatted(issued));
        assertThat(afterReissue).containsOnlyOnce("\"code\":")
            .contains("\"code\":\"%s\"".formatted(reissued));
    }

    private String signUp() {
        providers.kakao().confirm("kakao-token-1", "98765");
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

        return valueOf(body, "accessToken");
    }

    private String create(String authorization, String name) {
        return client.post()
            .uri("/v1/families")
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"name\": \"%s\"}".formatted(name))
            .exchange()
            .expectStatus()
            .isEqualTo(201)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    private String issueInviteCode(String authorization, String familyId) {
        return client.post()
            .uri("/v1/families/{familyId}/invite-codes", familyId)
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .exchange()
            .expectStatus()
            .isEqualTo(201)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    private String findInviteCodes(String authorization, String familyId) {
        return client.get()
            .uri("/v1/families/{familyId}/invite-codes", familyId)
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .exchange()
            .expectStatus()
            .isEqualTo(200)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    /** 응답 본문에서 문자열 필드의 값을 꺼낸다. */
    private static String valueOf(String body, String field) {
        String prefix = "\"%s\":\"".formatted(field);
        int start = body.indexOf(prefix) + prefix.length();

        return body.substring(start, body.indexOf('"', start));
    }

    private String findFamilies(String authorization) {
        return client.get()
            .uri("/v1/families")
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .exchange()
            .expectStatus()
            .isEqualTo(200)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

}
