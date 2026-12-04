package com.yakmeogeotgae.family;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.family.presentation.dto.FamilyCreateRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyJoinRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyResponse;
import com.yakmeogeotgae.family.presentation.dto.InviteCodeCheckRequest;
import com.yakmeogeotgae.family.presentation.dto.InviteCodeResponse;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.presentation.dto.SignUpResponse;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonContent;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

/** 가입한 회원이 가족을 만들고 내 가족 목록과 구성원 목록에서 확인하는 시나리오, 만든 가족의 초대 코드를 만들고 보는 시나리오, 다른 회원이 초대 코드로 참여하는 시나리오다. 카카오는 fake다. */
@E2ETest
class FamilyE2ETest {

    private final RestTestClient client;
    private final FakeSocialTokenClients providers;
    private final ObjectMapper objectMapper;

    FamilyE2ETest(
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

    @Covers({"58:AC-1", "58:AC-7", "58:AC-10"})
    @Test
    void 가입한_회원은_빈_목록에서_시작해_만든_가족_둘을_가족장으로_본다() {
        var authorization = "Bearer " + signUp();
        String before = findFamilies(authorization);

        create(authorization, "우리 가족");
        create(authorization, "본가");
        String after = findFamilies(authorization);

        assertThat(new JsonContent(before)).extractingPath("$.data").asArray().isEmpty();
        assertThat(new JsonContent(after))
            .hasPathSatisfying("$.data[*].name", v -> v.assertThat().asArray().containsExactlyInAnyOrder("우리 가족", "본가"))
            .hasPathSatisfying("$.data[*].leader", v -> v.assertThat().asArray().containsExactly(true, true));
    }

    @Covers({"59:AC-1", "59:AC-3"})
    @Test
    void 가족을_만든_회원은_구성원_목록에서_자기를_가족장으로_보고_구성원이_아닌_회원은_그_목록을_보지_못한다() {
        var leader = "Bearer " + signUp("kakao-token-1", "98765", "콩이 누나");
        var outsider = "Bearer " + signUp("kakao-token-2", "12345", "콩이 형");
        String familyId = create(leader, "우리 가족");

        String members = findMembers(leader, familyId, 200);
        String rejected = findMembers(outsider, familyId, 404);

        assertThat(new JsonContent(members))
            .hasPathSatisfying("$.data[*].nickname", v -> v.assertThat().asArray().containsExactly("콩이 누나"))
            .hasPathSatisfying("$.data[0].profileIcon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.data[0].leader", v -> v.assertThat().isEqualTo(true));
        assertThat(new JsonContent(rejected)).extractingPath("$.error.code").isEqualTo("DEFAULT_NOT_FOUND");
    }

    @Covers({"60:AC-1", "60:AC-2", "60:AC-3", "60:AC-5"})
    @Test
    void 가족장은_빈_목록에서_시작해_만든_코드를_보고_다시_만들면_새_코드_하나만_본다() {
        var authorization = "Bearer " + signUp();
        String familyId = create(authorization, "우리 가족");
        String before = findInviteCodes(authorization, familyId);

        String issued = dataOf(objectMapper, issueInviteCode(authorization, familyId), InviteCodeResponse.class).code();
        String afterIssue = findInviteCodes(authorization, familyId);
        String reissued = dataOf(objectMapper, issueInviteCode(authorization, familyId), InviteCodeResponse.class)
            .code();
        String afterReissue = findInviteCodes(authorization, familyId);

        assertThat(new JsonContent(before)).extractingPath("$.data").asArray().isEmpty();
        assertThat(issued).matches("[A-Z0-9]{6}");
        assertThat(new JsonContent(afterIssue)).extractingPath("$.data[*].code").asArray().containsExactly(issued);
        assertThat(new JsonContent(afterReissue)).extractingPath("$.data[*].code").asArray().containsExactly(reissued);
    }

    @Covers({"61:AC-1", "61:AC-2", "61:AC-3", "61:AC-4", "61:AC-5", "61:AC-8"})
    @Test
    void 초대받은_회원은_소문자_코드로_가족을_확인한_뒤에_참여하고_다시_발급하기_전의_코드는_쓰지_못한다() {
        var leader = "Bearer " + signUp("kakao-token-1", "98765", "콩이 누나");
        var invitee = "Bearer " + signUp("kakao-token-2", "12345", "콩이 형");
        var latecomer = "Bearer " + signUp("kakao-token-3", "55555", "콩이 동생");
        var familyId = create(leader, "우리 가족");
        var code = dataOf(objectMapper, issueInviteCode(leader, familyId), InviteCodeResponse.class).code();
        var entered = code.toLowerCase(Locale.ROOT);

        var checked = checkInviteCode(invitee, entered, 200);
        var beforeJoin = findFamilies(invitee);
        var joined = join(invitee, familyId, entered, 201);
        var members = findMembers(leader, familyId, 200);
        var checkedAgain = checkInviteCode(invitee, entered, 200);
        issueInviteCode(leader, familyId);
        var checkedOld = checkInviteCode(latecomer, entered, 404);
        var joinedOld = join(latecomer, familyId, entered, 404);

        assertThat(new JsonContent(checked))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("우리 가족"))
            .hasPathSatisfying("$.data.joined", v -> v.assertThat().isEqualTo(false));
        assertThat(new JsonContent(beforeJoin)).extractingPath("$.data").asArray().isEmpty();
        assertThat(new JsonContent(joined))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo(familyId))
            .hasPathSatisfying("$.data.leader", v -> v.assertThat().isEqualTo(false));
        assertThat(new JsonContent(members)).extractingPath("$.data[*].nickname").asArray().contains("콩이 형");
        assertThat(new JsonContent(checkedAgain)).extractingPath("$.data.joined").isEqualTo(true);
        assertThat(new JsonContent(checkedOld)).extractingPath("$.error.code").isEqualTo("DEFAULT_NOT_FOUND");
        assertThat(new JsonContent(joinedOld)).extractingPath("$.error.code").isEqualTo("DEFAULT_NOT_FOUND");
    }

    private String checkInviteCode(String authorization, String code, int status) {
        return client.post()
            .uri("/v1/invite-code-checks")
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .contentType(MediaType.APPLICATION_JSON)
            .body(objectMapper.writeValueAsString(new InviteCodeCheckRequest(code)))
            .exchange()
            .expectStatus()
            .isEqualTo(status)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    private String join(String authorization, String familyId, String code, int status) {
        return client.post()
            .uri("/v1/families/{familyId}/members", familyId)
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .contentType(MediaType.APPLICATION_JSON)
            .body(objectMapper.writeValueAsString(new FamilyJoinRequest(code)))
            .exchange()
            .expectStatus()
            .isEqualTo(status)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    private String findMembers(String authorization, String familyId, int status) {
        return client.get()
            .uri("/v1/families/{familyId}/members", familyId)
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .exchange()
            .expectStatus()
            .isEqualTo(status)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    private String signUp() {
        return signUp("kakao-token-1", "98765", "콩이 누나");
    }

    private String signUp(String providerToken, String providerMemberId, String nickname) {
        providers.kakao().confirm(providerToken, providerMemberId);
        var request = signUpRequest()
            .providerToken(providerToken)
            .nickname(nickname)
            .profileIcon(ProfileIcon.ICON_1)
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

    /** 만든 가족의 id를 돌려준다. */
    private String create(String authorization, String name) {
        String body = client.post()
            .uri("/v1/families")
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .contentType(MediaType.APPLICATION_JSON)
            .body(objectMapper.writeValueAsString(new FamilyCreateRequest(name)))
            .exchange()
            .expectStatus()
            .isEqualTo(201)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        return dataOf(objectMapper, body, FamilyResponse.class).id();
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
