package com.yakmeogeotgae.e2e;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.family.presentation.dto.FamilyCreateRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyJoinRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyRenameRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyResponse;
import com.yakmeogeotgae.family.presentation.dto.InviteCodeCheckRequest;
import com.yakmeogeotgae.family.presentation.dto.InviteCodeResponse;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.presentation.dto.MedicineRegisterRequest;
import com.yakmeogeotgae.medication.presentation.dto.MedicineResponse;
import com.yakmeogeotgae.medication.presentation.dto.MedicineUpdateRequest;
import com.yakmeogeotgae.medication.presentation.dto.PrescriptionCreateRequest;
import com.yakmeogeotgae.medication.presentation.dto.PrescriptionEndRequest;
import com.yakmeogeotgae.medication.presentation.dto.PrescriptionResponse;
import com.yakmeogeotgae.medication.presentation.dto.PrescriptionUpdateRequest;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.presentation.dto.MemberResponse;
import com.yakmeogeotgae.member.presentation.dto.MemberUpdateRequest;
import com.yakmeogeotgae.member.presentation.dto.MemberWithdrawRequest;
import com.yakmeogeotgae.member.presentation.dto.MemberWithdrawRequest.NextLeader;
import com.yakmeogeotgae.member.presentation.dto.SignUpResponse;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.presentation.dto.PetRegisterRequest;
import com.yakmeogeotgae.pet.presentation.dto.PetResponse;
import com.yakmeogeotgae.pet.presentation.dto.PetSendToStarRequest;
import com.yakmeogeotgae.pet.presentation.dto.PetUpdateRequest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ETest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonContent;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

/**
 * 가족 돌봄 여정. 가입한 회원이 프로필을 바꾸고 가족을 만든 뒤, 반려동물을 등록하고 초대 코드로 다른 회원을 맞이한다. 맞이한 회원도 반려동물을 등록하고 정보를 고치고, 가족장이 그 반려동물을 삭제한다.
 * 가족장이 남은 반려동물을 별로 보냈다가 되돌린다. 맞이한 회원이 약을 등록하면 가족장이 처방하지 않은 약을 삭제하고 약 목록에서 남은 약을 보고, 가족장이 되돌린 반려동물에게 그 약을 건다. 맞이한
 * 회원이 그 처방을 삭제하고 같은 약을 다시 건다. 맞이한 회원이 그 처방을 종료하고, 가족장이 같은 약을 다시 건다. 가족의 이름을 바꾸고, 혼자인 가족은 삭제한다. 구성원을 내보냈다가 다시 맞이하고,
 * 내보낸 가족을 삭제해도 안내는 남는다. 가족장은 다음 가족장을 골라 탈퇴한다. 카카오는 fake다.
 */
@E2ETest
@RequiredArgsConstructor
class FamilyJourneyE2ETest {

    private final FakeSocialTokenClients providers;
    private final ObjectMapper objectMapper;

    @LocalServerPort
    private int port;

    private RestTestClient client;

    @BeforeEach
    void setUp() {
        client = RestTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
    }

    @Covers({"96:AC-6", "15:AC-1", "18:AC-1", "58:AC-1", "59:AC-1", "60:AC-1", "61:AC-1", "61:AC-2", "61:AC-3",
        "61:AC-5",
        "89:AC-1", "89:AC-3", "64:AC-1", "64:AC-5", "64:AC-6", "64:AC-7", "65:AC-3", "107:AC-1", "107:AC-7",
        "107:AC-8", "108:AC-1", "108:AC-5", "109:AC-1", "109:AC-4", "121:AC-1", "122:AC-1", "123:AC-1", "126:AC-1",
        "126:AC-2", "128:AC-1", "128:AC-2", "130:AC-1",
        "125:AC-1"})
    @Test
    void 가족장은_초대한_회원과_함께하는_가족의_이름을_바꾸고_혼자인_가족을_삭제한_뒤_다음_가족장을_골라_탈퇴한다() {
        var leader = signUp("kakao-token-1", "98765", "콩이 누나");

        var update = new MemberUpdateRequest("콩이 엄마", ProfileIcon.ICON_2);
        send(HttpMethod.PATCH, "/v1/members/me", leader, json(update), 200);
        var myInfo = send(HttpMethod.GET, "/v1/members/me", leader, null, 200);
        var create = new FamilyCreateRequest("우리 가족");
        var created = send(HttpMethod.POST, "/v1/families", leader, json(create), 201);
        var familyId = dataOf(objectMapper, created, FamilyResponse.class).id();
        var families = send(HttpMethod.GET, "/v1/families", leader, null, 200);
        var petsPath = "/v1/families/%s/pets".formatted(familyId);
        var noPets = send(HttpMethod.GET, petsPath, leader, null, 200);
        var bori = new PetRegisterRequest(PetType.DOG, "보리", PetIcon.ICON_1);
        var registered = send(HttpMethod.POST, petsPath, leader, json(bori), 201);
        var inviteCodePath = "/v1/families/%s/invite-code".formatted(familyId);
        var issued = send(HttpMethod.POST, inviteCodePath, leader, null, 201);
        var code = dataOf(objectMapper, issued, InviteCodeResponse.class).code();
        var shown = send(HttpMethod.GET, inviteCodePath, leader, null, 200);

        var invitee = signUp("kakao-token-2", "12345", "콩이 형");
        var entered = code.toLowerCase(Locale.ROOT);
        var check = new InviteCodeCheckRequest(entered);
        var checked = send(HttpMethod.POST, "/v1/invite-code-checks", invitee, json(check), 200);
        var membersPath = "/v1/families/%s/members".formatted(familyId);
        var join = new FamilyJoinRequest(entered);
        var joined = send(HttpMethod.POST, membersPath, invitee, json(join), 201);
        var checkedAgain = send(HttpMethod.POST, "/v1/invite-code-checks", invitee, json(check), 200);
        var members = send(HttpMethod.GET, membersPath, leader, null, 200);
        var nabi = new PetRegisterRequest(PetType.CAT, "나비", PetIcon.ICON_2);
        var registeredNabi = send(HttpMethod.POST, petsPath, invitee, json(nabi), 201);
        var pets = send(HttpMethod.GET, petsPath, invitee, null, 200);
        var nabiPath = petsPath + "/" + dataOf(objectMapper, registeredNabi, PetResponse.class).id();
        var cheese = new PetUpdateRequest(PetType.CAT, "치즈", PetIcon.ICON_1);
        send(HttpMethod.PATCH, nabiPath, invitee, json(cheese), 200);
        var updatedPets = send(HttpMethod.GET, petsPath, leader, null, 200);
        send(HttpMethod.DELETE, nabiPath, leader, null, 200);
        var petsAfterDelete = send(HttpMethod.GET, petsPath, invitee, null, 200);
        var starPetsPath = "/v1/families/%s/star-pets".formatted(familyId);
        var boriId = dataOf(objectMapper, registered, PetResponse.class).id();
        var sendToStar = new PetSendToStarRequest(Long.valueOf(boriId));
        send(HttpMethod.POST, starPetsPath, leader, json(sendToStar), 201);
        var petsAfterSendToStar = send(HttpMethod.GET, petsPath, invitee, null, 200);
        var starPets = send(HttpMethod.GET, starPetsPath, invitee, null, 200);
        send(HttpMethod.DELETE, starPetsPath + "/" + boriId, leader, null, 200);
        var petsAfterBringBack = send(HttpMethod.GET, petsPath, invitee, null, 200);
        var starPetsAfterBringBack = send(HttpMethod.GET, starPetsPath, invitee, null, 200);
        var medicinesPath = "/v1/families/%s/medicines".formatted(familyId);
        var apoquel = new MedicineRegisterRequest("아포퀠 5.4mg", DoseUnit.TABLET, "밥 먹고 먹이기");
        var registeredMedicine = send(HttpMethod.POST, medicinesPath, invitee, json(apoquel), 201);
        var apoquelId = dataOf(objectMapper, registeredMedicine, MedicineResponse.class).id();
        var heart = new MedicineRegisterRequest("심장약", DoseUnit.ML, null);
        var registeredHeart = send(HttpMethod.POST, medicinesPath, invitee, json(heart), 201);
        var heartId = dataOf(objectMapper, registeredHeart, MedicineResponse.class).id();
        send(HttpMethod.DELETE, medicinesPath + "/" + heartId, leader, null, 200);
        var medicines = send(HttpMethod.GET, medicinesPath, leader, null, 200);
        var prescriptionsPath = petsPath + "/" + boriId + "/prescriptions";
        var everyMorning = new PrescriptionCreateRequest(
            Long.valueOf(apoquelId),
            RepeatType.DAILY,
            null,
            null,
            null,
            List.of(new PrescriptionCreateRequest.DoseTime(LocalTime.of(8, 0), BigDecimal.ONE)),
            LocalDate.now().plusDays(1),
            null
        );
        var prescribed = send(HttpMethod.POST, prescriptionsPath, leader, json(everyMorning), 201);
        var prescriptionId = dataOf(objectMapper, prescribed, PrescriptionResponse.class).id();
        send(HttpMethod.DELETE, prescriptionsPath + "/" + prescriptionId, invitee, null, 200);
        var redone = send(HttpMethod.POST, prescriptionsPath, invitee, json(everyMorning), 201);
        var redoneId = dataOf(objectMapper, redone, PrescriptionResponse.class).id();
        var endedPrescriptionsPath = petsPath + "/" + boriId + "/ended-prescriptions";
        var end = new PrescriptionEndRequest(Long.valueOf(redoneId));
        send(HttpMethod.POST, endedPrescriptionsPath, invitee, json(end), 200);
        var prescribedAgain = send(HttpMethod.POST, prescriptionsPath, leader, json(everyMorning), 201);
        var memoOnly = new MedicineUpdateRequest("아포퀠 5.4mg", DoseUnit.TABLET, "저녁에 먹이기");
        var updatedMedicine = send(HttpMethod.PUT, medicinesPath + "/" + apoquelId, leader, json(memoOnly), 200);
        var activeId = dataOf(objectMapper, prescribedAgain, PrescriptionResponse.class).id();
        var tomorrow = LocalDate.now().plusDays(1);
        var everyOtherEvening = new PrescriptionUpdateRequest(
            RepeatType.EVERY_N_DAYS,
            null,
            2,
            null,
            tomorrow,
            List.of(new PrescriptionCreateRequest.DoseTime(LocalTime.of(20, 0), BigDecimal.ONE)),
            null
        );
        var updatedPrescription = send(
            HttpMethod.PUT,
            prescriptionsPath + "/" + activeId,
            invitee,
            json(everyOtherEvening),
            200
        );

        var familyPath = "/v1/families/%s".formatted(familyId);
        var rename = new FamilyRenameRequest("콩이네");
        var renamed = send(HttpMethod.PATCH, familyPath, leader, json(rename), 200);
        var renamedFamilies = send(HttpMethod.GET, "/v1/families", invitee, null, 200);
        var refused = send(HttpMethod.DELETE, familyPath, leader, null, 409);

        var createSolo = new FamilyCreateRequest("본가");
        var solo = send(HttpMethod.POST, "/v1/families", leader, json(createSolo), 201);
        var soloId = dataOf(objectMapper, solo, FamilyResponse.class).id();
        var soloPath = "/v1/families/%s".formatted(soloId);
        var soloIssued = send(HttpMethod.POST, soloPath + "/invite-code", leader, null, 201);
        var soloCode = dataOf(objectMapper, soloIssued, InviteCodeResponse.class).code();
        send(HttpMethod.DELETE, soloPath, leader, null, 200);
        var remainingFamilies = send(HttpMethod.GET, "/v1/families", leader, null, 200);
        send(HttpMethod.GET, soloPath + "/members", leader, null, 404);
        send(HttpMethod.POST, "/v1/invite-code-checks", invitee, json(new InviteCodeCheckRequest(soloCode)), 404);
        send(HttpMethod.POST, soloPath + "/members", invitee, json(new FamilyJoinRequest(soloCode)), 404);

        var inviteeInfo = send(HttpMethod.GET, "/v1/members/me", invitee, null, 200);
        var inviteeId = dataOf(objectMapper, inviteeInfo, MemberResponse.class).id();
        var nextLeader = new NextLeader(Long.valueOf(familyId), Long.valueOf(inviteeId));
        var withdraw = new MemberWithdrawRequest(null, null, List.of(nextLeader));
        send(HttpMethod.DELETE, "/v1/members/me", leader, json(withdraw), 200);
        var familiesAfterWithdrawal = send(HttpMethod.GET, "/v1/families", invitee, null, 200);
        var membersAfterWithdrawal = send(HttpMethod.GET, membersPath, invitee, null, 200);

        assertThat(new JsonContent(myInfo))
            .hasPathSatisfying("$.data.nickname", v -> v.assertThat().isEqualTo("콩이 엄마"))
            .hasPathSatisfying("$.data.profileIcon", v -> v.assertThat().isEqualTo("ICON_2"));
        assertThat(new JsonContent(families))
            .hasPathSatisfying("$.data[*].name", v -> v.assertThat().asArray().containsExactly("우리 가족"))
            .hasPathSatisfying("$.data[0].leader", v -> v.assertThat().isEqualTo(true));
        assertThat(new JsonContent(noPets)).extractingPath("$.data")
            .asArray()
            .isEmpty();
        assertThat(new JsonContent(registered))
            .hasPathSatisfying("$.data.type", v -> v.assertThat().isEqualTo("DOG"))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("보리"))
            .hasPathSatisfying("$.data.icon", v -> v.assertThat().isEqualTo("ICON_1"));
        assertThat(new JsonContent(shown)).extractingPath("$.data.code").isEqualTo(code);
        assertThat(new JsonContent(checked))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("우리 가족"))
            .hasPathSatisfying("$.data.joined", v -> v.assertThat().isEqualTo(false));
        assertThat(new JsonContent(joined))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo(familyId))
            .hasPathSatisfying("$.data.leader", v -> v.assertThat().isEqualTo(false));
        assertThat(new JsonContent(checkedAgain)).extractingPath("$.data.joined").isEqualTo(true);
        assertThat(new JsonContent(members)).extractingPath("$.data[*].nickname")
            .asArray()
            .containsExactlyInAnyOrder("콩이 엄마", "콩이 형");
        assertThat(new JsonContent(pets)).extractingPath("$.data[*].name")
            .asArray()
            .containsExactlyInAnyOrder("보리", "나비");
        assertThat(new JsonContent(updatedPets)).extractingPath("$.data[*].name")
            .asArray()
            .containsExactlyInAnyOrder("보리", "치즈");
        assertThat(new JsonContent(petsAfterDelete)).extractingPath("$.data[*].name")
            .asArray()
            .containsExactly("보리");
        assertThat(new JsonContent(petsAfterSendToStar)).extractingPath("$.data")
            .asArray()
            .isEmpty();
        assertThat(new JsonContent(starPets)).extractingPath("$.data[*].name")
            .asArray()
            .containsExactly("보리");
        assertThat(new JsonContent(petsAfterBringBack)).extractingPath("$.data[*].name")
            .asArray()
            .containsExactly("보리");
        assertThat(new JsonContent(starPetsAfterBringBack)).extractingPath("$.data")
            .asArray()
            .isEmpty();
        assertThat(new JsonContent(registeredMedicine))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("아포퀠 5.4mg"))
            .hasPathSatisfying("$.data.unit", v -> v.assertThat().isEqualTo("TABLET"))
            .hasPathSatisfying("$.data.memo", v -> v.assertThat().isEqualTo("밥 먹고 먹이기"));
        assertThat(new JsonContent(medicines)).extractingPath("$.data[*].id")
            .asArray()
            .containsExactly(apoquelId);
        assertThat(new JsonContent(prescribed))
            .hasPathSatisfying("$.data.petId", v -> v.assertThat().isEqualTo(boriId))
            .hasPathSatisfying("$.data.medicineId", v -> v.assertThat().isEqualTo(apoquelId))
            .hasPathSatisfying("$.data.repeatType", v -> v.assertThat().isEqualTo("DAILY"))
            .hasPathSatisfying("$.data.doseTimes[0].time", v -> v.assertThat().isEqualTo("08:00"));
        assertThat(new JsonContent(prescribedAgain))
            .hasPathSatisfying("$.data.medicineId", v -> v.assertThat().isEqualTo(apoquelId))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isNotEqualTo(prescriptionId));
        assertThat(new JsonContent(updatedMedicine)).extractingPath("$.data.memo").isEqualTo("저녁에 먹이기");
        assertThat(new JsonContent(updatedPrescription))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo(activeId))
            .hasPathSatisfying("$.data.repeatType", v -> v.assertThat().isEqualTo("EVERY_N_DAYS"))
            .hasPathSatisfying("$.data.intervalStartDate", v -> v.assertThat().isEqualTo(tomorrow.toString()))
            .hasPathSatisfying("$.data.doseTimes[0].time", v -> v.assertThat().isEqualTo("20:00"));
        assertThat(new JsonContent(renamed)).extractingPath("$.data.name").isEqualTo("콩이네");
        assertThat(new JsonContent(renamedFamilies)).extractingPath("$.data[*].name")
            .asArray()
            .containsExactly("콩이네");
        assertThat(new JsonContent(refused)).extractingPath("$.error.code").isEqualTo("FAMILY_HAS_OTHER_MEMBERS");
        assertThat(new JsonContent(remainingFamilies)).extractingPath("$.data[*].id")
            .asArray()
            .containsExactly(familyId);
        assertThat(new JsonContent(familiesAfterWithdrawal))
            .hasPathSatisfying("$.data[*].id", v -> v.assertThat().asArray().containsExactly(familyId))
            .hasPathSatisfying("$.data[0].leader", v -> v.assertThat().isEqualTo(true));
        assertThat(new JsonContent(membersAfterWithdrawal)).extractingPath("$.data[*].nickname")
            .asArray()
            .containsExactly("콩이 형");
    }

    @Covers({"62:AC-1", "62:AC-6", "62:AC-8", "62:AC-9", "62:AC-11", "62:AC-12", "62:AC-15", "64:AC-8", "64:AC-9"})
    @Test
    void 내보내진_회원은_차단이_풀리면_다시_참여하고_다시_내보낸_가족이_삭제돼도_안내를_확인한다() {
        var leader = signUp("kakao-token-1", "98765", "콩이 누나");
        var removed = signUp("kakao-token-2", "12345", "콩이 형");
        var myInfo = send(HttpMethod.GET, "/v1/members/me", removed, null, 200);
        var removedId = dataOf(objectMapper, myInfo, MemberResponse.class).id();
        var create = new FamilyCreateRequest("우리 가족");
        var created = send(HttpMethod.POST, "/v1/families", leader, json(create), 201);
        var familyId = dataOf(objectMapper, created, FamilyResponse.class).id();
        var issued = send(HttpMethod.POST, "/v1/families/%s/invite-code".formatted(familyId), leader, null, 201);
        var code = dataOf(objectMapper, issued, InviteCodeResponse.class).code();
        var membersPath = "/v1/families/%s/members".formatted(familyId);
        var check = json(new InviteCodeCheckRequest(code));
        var join = json(new FamilyJoinRequest(code));
        send(HttpMethod.POST, membersPath, removed, join, 201);

        send(HttpMethod.DELETE, membersPath + "/" + removedId, leader, null, 200);
        var membersAfterRemoval = send(HttpMethod.GET, membersPath, leader, null, 200);
        var notices = send(HttpMethod.GET, "/v1/removal-notices", removed, null, 200);
        send(HttpMethod.DELETE, "/v1/removal-notices/" + familyId, removed, null, 200);
        var noticesAfterConfirm = send(HttpMethod.GET, "/v1/removal-notices", removed, null, 200);
        var checkRefused = send(HttpMethod.POST, "/v1/invite-code-checks", removed, check, 403);
        var joinRefused = send(HttpMethod.POST, membersPath, removed, join, 403);
        var bansPath = "/v1/families/%s/bans".formatted(familyId);
        var bans = send(HttpMethod.GET, bansPath, leader, null, 200);
        send(HttpMethod.DELETE, bansPath + "/" + removedId, leader, null, 200);
        var bansAfterUnban = send(HttpMethod.GET, bansPath, leader, null, 200);
        send(HttpMethod.POST, membersPath, removed, join, 201);
        var members = send(HttpMethod.GET, membersPath, leader, null, 200);
        send(HttpMethod.DELETE, membersPath + "/" + removedId, leader, null, 200);
        send(HttpMethod.DELETE, "/v1/families/" + familyId, leader, null, 200);
        var noticesAfterDelete = send(HttpMethod.GET, "/v1/removal-notices", removed, null, 200);
        send(HttpMethod.DELETE, "/v1/removal-notices/" + familyId, removed, null, 200);
        var noticesAfterLastConfirm = send(HttpMethod.GET, "/v1/removal-notices", removed, null, 200);

        assertThat(new JsonContent(membersAfterRemoval)).extractingPath("$.data[*].nickname")
            .asArray()
            .containsExactly("콩이 누나");
        assertThat(new JsonContent(notices)).extractingPath("$.data[*].familyName")
            .asArray()
            .containsExactly("우리 가족");
        assertThat(new JsonContent(noticesAfterConfirm)).extractingPath("$.data")
            .asArray()
            .isEmpty();
        assertThat(new JsonContent(checkRefused)).extractingPath("$.error.code").isEqualTo("FAMILY_BANNED");
        assertThat(new JsonContent(joinRefused)).extractingPath("$.error.code").isEqualTo("FAMILY_BANNED");
        assertThat(new JsonContent(bans)).extractingPath("$.data[*].nickname")
            .asArray()
            .containsExactly("콩이 형");
        assertThat(new JsonContent(bansAfterUnban)).extractingPath("$.data")
            .asArray()
            .isEmpty();
        assertThat(new JsonContent(members)).extractingPath("$.data[*].nickname")
            .asArray()
            .containsExactlyInAnyOrder("콩이 누나", "콩이 형");
        assertThat(new JsonContent(noticesAfterDelete)).extractingPath("$.data[*].familyName")
            .asArray()
            .containsExactly("우리 가족");
        assertThat(new JsonContent(noticesAfterLastConfirm)).extractingPath("$.data")
            .asArray()
            .isEmpty();
    }

    /** 가입하고 액세스 토큰을 돌려준다. */
    private String signUp(String providerToken, String providerMemberId, String nickname) {
        providers.kakao().confirm(providerToken, providerMemberId);
        var request = signUpRequest()
            .providerToken(providerToken)
            .nickname(nickname)
            .create();
        var body = send(HttpMethod.POST, "/v1/members", null, json(request), 201);

        return dataOf(objectMapper, body, SignUpResponse.class).accessToken();
    }

    private String json(Object request) {
        return objectMapper.writeValueAsString(request);
    }

    private String send(HttpMethod method, String path, String accessToken, String body, int expectedStatus) {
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

}
