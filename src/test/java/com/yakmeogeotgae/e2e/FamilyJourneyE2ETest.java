package com.yakmeogeotgae.e2e;

import static com.yakmeogeotgae.member.fixture.MemberSignUpRequestFixture.signUpRequest;
import static com.yakmeogeotgae.shared.ResponseData.dataOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.family.dto.request.FamilyCreateRequest;
import com.yakmeogeotgae.family.dto.request.FamilyJoinRequest;
import com.yakmeogeotgae.family.dto.request.InviteCodeCheckRequest;
import com.yakmeogeotgae.family.dto.response.FamilyResponse;
import com.yakmeogeotgae.family.dto.response.InviteCodeResponse;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.dto.request.DoseRecordCreateRequest;
import com.yakmeogeotgae.medication.dto.request.DoseRecordCreateRequest.GivenType;
import com.yakmeogeotgae.medication.dto.request.MedicineRegisterRequest;
import com.yakmeogeotgae.medication.dto.request.PrescriptionCreateRequest;
import com.yakmeogeotgae.medication.dto.request.PrescriptionEndRequest;
import com.yakmeogeotgae.medication.dto.response.DoseResponse;
import com.yakmeogeotgae.medication.dto.response.MedicineResponse;
import com.yakmeogeotgae.medication.dto.response.PrescriptionResponse;
import com.yakmeogeotgae.member.dto.request.MemberWithdrawRequest;
import com.yakmeogeotgae.member.dto.request.MemberWithdrawRequest.NextLeader;
import com.yakmeogeotgae.member.dto.response.SignUpResponse;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.dto.request.PetRegisterRequest;
import com.yakmeogeotgae.pet.dto.response.PetResponse;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.E2ERequests;
import com.yakmeogeotgae.shared.E2ETest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.test.json.JsonContent;
import tools.jackson.databind.ObjectMapper;

@E2ETest
@RequiredArgsConstructor
class FamilyJourneyE2ETest {

    private final FakeSocialTokenClients providers;
    private final ObjectMapper objectMapper;

    @LocalServerPort
    private int port;

    private E2ERequests requests;

    @BeforeEach
    void setUp() {
        requests = new E2ERequests(port, objectMapper);
    }

    @Test
    void 초대받아_참여한_회원이_약을_등록하면_가족장이_반려동물에게_걸고_초대받은_회원이_먹임을_기록하고_처방을_종료한다() {
        var leader = signUp("kakao-token-1", "98765", "콩이 누나").accessToken();

        var create = new FamilyCreateRequest("우리 가족");
        var created = requests.send(HttpMethod.POST, "/v1/families", leader, requests.json(create), 201);
        assertThat(new JsonContent(created))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("우리 가족"))
            .hasPathSatisfying("$.data.leader", v -> v.assertThat().isEqualTo(true));
        var familyId = dataOf(objectMapper, created, FamilyResponse.class).id();

        var inviteCodePath = "/v1/families/%s/invite-code".formatted(familyId);
        var issued = requests.send(HttpMethod.POST, inviteCodePath, leader, null, 201);
        var code = dataOf(objectMapper, issued, InviteCodeResponse.class).code();

        var invitee = signUp("kakao-token-2", "12345", "콩이 형").accessToken();
        var entered = code.toLowerCase(Locale.ROOT);
        var check = new InviteCodeCheckRequest(entered);
        var checked = requests.send(HttpMethod.POST, "/v1/invite-code-checks", invitee, requests.json(check), 200);
        assertThat(new JsonContent(checked))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("우리 가족"))
            .hasPathSatisfying("$.data.joined", v -> v.assertThat().isEqualTo(false));

        var membersPath = "/v1/families/%s/members".formatted(familyId);
        var join = new FamilyJoinRequest(entered);
        var joined = requests.send(HttpMethod.POST, membersPath, invitee, requests.json(join), 201);
        assertThat(new JsonContent(joined))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo(familyId.intValue()))
            .hasPathSatisfying("$.data.leader", v -> v.assertThat().isEqualTo(false));

        var members = requests.send(HttpMethod.GET, membersPath, leader, null, 200);
        assertThat(new JsonContent(members)).extractingPath("$.data[*].nickname")
            .asArray()
            .containsExactlyInAnyOrder("콩이 누나", "콩이 형");

        var petsPath = "/v1/families/%s/pets".formatted(familyId);
        var bori = new PetRegisterRequest(PetType.DOG, "보리", PetIcon.ICON_1);
        var registeredPet = requests.send(HttpMethod.POST, petsPath, leader, requests.json(bori), 201);
        assertThat(new JsonContent(registeredPet))
            .hasPathSatisfying("$.data.type", v -> v.assertThat().isEqualTo("DOG"))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("보리"))
            .hasPathSatisfying("$.data.icon", v -> v.assertThat().isEqualTo("ICON_1"));
        var boriId = dataOf(objectMapper, registeredPet, PetResponse.class).id();

        var medicinesPath = "/v1/families/%s/medicines".formatted(familyId);
        var apoquel = new MedicineRegisterRequest("아포퀠 5.4mg", DoseUnit.TABLET, "밥 먹고 먹이기");
        var registeredMedicine = requests
            .send(HttpMethod.POST, medicinesPath, invitee, requests.json(apoquel), 201);
        assertThat(new JsonContent(registeredMedicine))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("아포퀠 5.4mg"))
            .hasPathSatisfying("$.data.unit", v -> v.assertThat().isEqualTo("TABLET"))
            .hasPathSatisfying("$.data.memo", v -> v.assertThat().isEqualTo("밥 먹고 먹이기"));
        var apoquelId = dataOf(objectMapper, registeredMedicine, MedicineResponse.class).id();

        var prescriptionsPath = petsPath + "/" + boriId + "/prescriptions";
        var doseTime = doseTimeRecordableNow();
        var everyDay = new PrescriptionCreateRequest(
            apoquelId,
            RepeatType.DAILY,
            null,
            null,
            null,
            List.of(new PrescriptionCreateRequest.DoseTime(doseTime, BigDecimal.ONE)),
            LocalDate.now(),
            null
        );
        var prescribed = requests
            .send(HttpMethod.POST, prescriptionsPath, leader, requests.json(everyDay), 201);
        assertThat(new JsonContent(prescribed))
            .hasPathSatisfying("$.data.petId", v -> v.assertThat().isEqualTo(boriId.intValue()))
            .hasPathSatisfying("$.data.medicineId", v -> v.assertThat().isEqualTo(apoquelId.intValue()))
            .hasPathSatisfying("$.data.repeatType", v -> v.assertThat().isEqualTo("DAILY"))
            .hasPathSatisfying("$.data.doseTimes[0].time", v -> v.assertThat().isEqualTo(doseTime.toString()));
        var prescriptionId = dataOf(objectMapper, prescribed, PrescriptionResponse.class).id();

        var dosesPath = "/v1/families/%s/doses".formatted(familyId);
        var doses = requests.send(HttpMethod.GET, dosesPath, invitee, null, 200);
        assertThat(new JsonContent(doses))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.data[0].petName", v -> v.assertThat().isEqualTo("보리"))
            .hasPathSatisfying("$.data[0].progressStatus", v -> v.assertThat().isEqualTo("PENDING"));
        var doseId = dataOf(objectMapper, doses, DoseResponse[].class)[0].id();

        var give = new DoseRecordCreateRequest(GivenType.GIVEN);
        requests.send(HttpMethod.POST, dosesPath + "/" + doseId + "/record", invitee, requests.json(give), 201);
        var dosesAfterGiven = requests.send(HttpMethod.GET, dosesPath, leader, null, 200);
        assertThat(new JsonContent(dosesAfterGiven))
            .hasPathSatisfying("$.data[0].progressStatus", v -> v.assertThat().isEqualTo("GIVEN"))
            .hasPathSatisfying("$.data[0].record.recorder.nickname", v -> v.assertThat().isEqualTo("콩이 형"));

        var endedPrescriptionsPath = petsPath + "/" + boriId + "/ended-prescriptions";
        var end = new PrescriptionEndRequest(prescriptionId);
        requests.send(HttpMethod.POST, endedPrescriptionsPath, invitee, requests.json(end), 200);
    }

    @Covers("65:AC-3")
    @Test
    void 가족장이_다음_가족장을_골라_탈퇴하면_남은_회원이_가족장이_된다() {
        var leader = signUp("kakao-token-1", "98765", "콩이 누나").accessToken();
        var invitee = signUp("kakao-token-2", "12345", "콩이 형");
        var familyId = createFamilyOfTwo(leader, invitee.accessToken(), "우리 가족");

        var nextLeader = new NextLeader(familyId, invitee.member().id());
        var withdraw = new MemberWithdrawRequest(null, null, List.of(nextLeader));
        requests.send(HttpMethod.DELETE, "/v1/members/me", leader, requests.json(withdraw), 200);

        var families = requests.send(HttpMethod.GET, "/v1/families", invitee.accessToken(), null, 200);
        assertThat(new JsonContent(families))
            .hasPathSatisfying("$.data[*].id", v -> v.assertThat().asArray().containsExactly(familyId.intValue()))
            .hasPathSatisfying("$.data[0].leader", v -> v.assertThat().isEqualTo(true));

        var membersPath = "/v1/families/%s/members".formatted(familyId);
        var members = requests.send(HttpMethod.GET, membersPath, invitee.accessToken(), null, 200);
        assertThat(new JsonContent(members)).extractingPath("$.data[*].nickname")
            .asArray()
            .containsExactly("콩이 형");
    }

    @Covers({"64:AC-8", "64:AC-9"})
    @Test
    void 내보내진_회원은_그_가족이_삭제돼도_안내를_보고_확인한다() {
        var leader = signUp("kakao-token-1", "98765", "콩이 누나").accessToken();
        var removed = signUp("kakao-token-2", "12345", "콩이 형");
        var familyId = createFamilyOfTwo(leader, removed.accessToken(), "우리 가족");

        var membersPath = "/v1/families/%s/members".formatted(familyId);
        var removedPath = membersPath + "/" + removed.member().id();
        requests.send(HttpMethod.DELETE, removedPath, leader, null, 200);
        requests.send(HttpMethod.DELETE, "/v1/families/" + familyId, leader, null, 200);

        var notices = requests.send(HttpMethod.GET, "/v1/removal-notices", removed.accessToken(), null, 200);
        assertThat(new JsonContent(notices)).extractingPath("$.data[*].familyName")
            .asArray()
            .containsExactly("우리 가족");

        requests.send(HttpMethod.DELETE, "/v1/removal-notices/" + familyId, removed.accessToken(), null, 200);
        var afterConfirm = requests.send(HttpMethod.GET, "/v1/removal-notices", removed.accessToken(), null, 200);
        assertThat(new JsonContent(afterConfirm)).extractingPath("$.data")
            .asArray()
            .isEmpty();
    }

    /** 처방을 건 시각 뒤라 오늘 복용이 생기고, 1시간 안이라 바로 먹임을 기록할 수 있는 시각이다. 23시 59분에는 그런 시각이 없어 이 테스트가 실패한다. */
    private LocalTime doseTimeRecordableNow() {
        var now = LocalTime.now().truncatedTo(ChronoUnit.MINUTES);
        var lastMinute = LocalTime.of(23, 59);

        return now.isBefore(lastMinute.minusMinutes(30)) ? now.plusMinutes(30) : lastMinute;
    }

    private SignUpResponse signUp(String providerToken, String socialId, String nickname) {
        providers.kakao().confirm(providerToken, socialId);
        var request = signUpRequest()
            .providerToken(providerToken)
            .nickname(nickname)
            .create();
        var body = requests.send(HttpMethod.POST, "/v1/members", null, requests.json(request), 201);

        return dataOf(objectMapper, body, SignUpResponse.class);
    }

    private Long createFamilyOfTwo(String leader, String invitee, String name) {
        var create = new FamilyCreateRequest(name);
        var created = requests.send(HttpMethod.POST, "/v1/families", leader, requests.json(create), 201);
        var familyId = dataOf(objectMapper, created, FamilyResponse.class).id();

        var inviteCodePath = "/v1/families/%s/invite-code".formatted(familyId);
        var issued = requests.send(HttpMethod.POST, inviteCodePath, leader, null, 201);
        var code = dataOf(objectMapper, issued, InviteCodeResponse.class).code();

        var membersPath = "/v1/families/%s/members".formatted(familyId);
        var join = new FamilyJoinRequest(code);
        requests.send(HttpMethod.POST, membersPath, invitee, requests.json(join), 201);

        return familyId;
    }

}
