package com.yakmeogeotgae.notification.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.FakePushClient;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.notification.domain.NudgePhrase;
import com.yakmeogeotgae.notification.dto.command.NewNudge;
import com.yakmeogeotgae.notification.dto.result.ReceiverToNudge;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import com.yakmeogeotgae.notification.infrastructure.NudgeRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.AsyncTasks;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
@RequiredArgsConstructor
class NudgeServiceTest {

    private final NudgeService nudgeService;
    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final FakePushClient pushClient;
    private final AsyncTasks asyncTasks;
    private final NudgeRepository nudgeRepository;
    private final DoseRepository doseRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final MemberRepository memberRepository;
    private final DeviceTokenRepository deviceTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Test
    void 가족장이_아닌_구성원도_구성원_둘을_골라_잔소리를_보내면_두_구성원의_기기로_가고_보낸_회원에게는_가지_않는다() {
        var sisterId = signUp("sister-phone");
        var motherId = signUp("mother-phone");
        var fatherId = signUp("father-phone");
        var familyId = createFamily(sisterId, motherId, fatherId);
        var doseId = saveDose(familyId);

        nudgeService.sendNudge(motherId, familyId, doseId, nudgeTo(sisterId, fatherId));

        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).singleElement()
            .satisfies(push -> assertThat(push.fcmTokens()).containsExactlyInAnyOrder("sister-phone", "father-phone"));
    }

    @Covers("196:AC-5")
    @Test
    void 푸시를_보내지_못해도_잔소리는_남고_반려동물의_이름_없이_로그를_남긴다(CapturedOutput output) {
        var sisterId = signUp("sister-phone");
        var fatherId = signUp("father-phone");
        var familyId = createFamily(sisterId, fatherId);
        var doseId = saveDose(familyId);
        pushClient.fail();

        nudgeService.sendNudge(sisterId, familyId, doseId, nudgeTo(fatherId));

        asyncTasks.awaitAll();
        assertThat(nudgeRepository.count()).isOne();
        assertThat(output.getOut().lines())
            .filteredOn(line -> line.contains("비동기 작업 실패"))
            .singleElement(STRING)
            .contains("ERROR", "NudgeNotifier", "doseId=" + doseId)
            .doesNotContain("콩이");
    }

    @Covers("196:AC-5")
    @Test
    void FCM의_응답이_오지_않아도_잔소리는_저장되고_기다리지_않고_끝난다() {
        var sisterId = signUp("sister-phone");
        var fatherId = signUp("father-phone");
        var familyId = createFamily(sisterId, fatherId);
        var doseId = saveDose(familyId);
        pushClient.hang();

        nudgeService.sendNudge(sisterId, familyId, doseId, nudgeTo(fatherId));

        assertThat(nudgeRepository.count()).isOne();
        assertThat(pushClient.pushes()).isEmpty();
        pushClient.respond();
        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).hasSize(1);
    }

    @Covers({"196:AC-16", "R-NOTI-4"})
    @Test
    void 구성원이_아닌_회원이_잔소리를_보내면_리소스를_찾을_수_없다고_거절한다() {
        var sisterId = signUp("sister-phone");
        var strangerId = signUp("stranger-phone");
        var familyId = createFamily(sisterId);
        var doseId = saveDose(familyId);

        assertRejected(
            () -> nudgeService.sendNudge(strangerId, familyId, doseId, nudgeTo(sisterId)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(nudgeRepository.count()).isZero();
    }

    @Test
    void 다른_가족의_복용에_잔소리를_보내면_리소스를_찾을_수_없다고_거절한다() {
        var sisterId = signUp("sister-phone");
        var fatherId = signUp("father-phone");
        var familyId = createFamily(sisterId, fatherId);
        var othersDoseId = saveDose(createFamily(signUp("other-phone")));

        assertRejected(
            () -> nudgeService.sendNudge(sisterId, familyId, othersDoseId, nudgeTo(fatherId)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(nudgeRepository.count()).isZero();
    }

    @Covers({"196:AC-22", "R-NOTI-5"})
    @Test
    void 두_구성원이_한_구성원에게_동시에_보내면_하나만_가고_다른_하나는_대기_중이라고_거절한다() throws Exception {
        var sisterId = signUp("sister-phone");
        var motherId = signUp("mother-phone");
        var fatherId = signUp("father-phone");
        var familyId = createFamily(sisterId, motherId, fatherId);
        var doseId = saveDose(familyId);
        var senders = List.of(sisterId, motherId);
        var ready = new CountDownLatch(senders.size());
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(senders.size());
        try {
            var futures = new ArrayList<Future<String>>();
            for (Long senderId : senders) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        nudgeService.sendNudge(senderId, familyId, doseId, nudgeTo(fatherId));
                        return "보냄";
                    } catch (CustomException e) {
                        return e.getErrorCode().name();
                    }
                }));
            }
            ready.await(10, TimeUnit.SECONDS);
            start.countDown();

            var outcomes = new ArrayList<String>();
            for (Future<String> future : futures) {
                outcomes.add(future.get(30, TimeUnit.SECONDS));
            }

            asyncTasks.awaitAll();
            assertThat(outcomes).containsExactlyInAnyOrder("보냄", "NUDGE_RECEIVER_WAITING");
            assertThat(nudgeRepository.count()).isOne();
            assertThat(pushClient.pushes()).hasSize(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Covers({"197:AC-1", "197:AC-2"})
    @Test
    void 잔소리를_보낸_뒤_다른_구성원이_받을_구성원을_보면_자신은_없고_받은_구성원에게만_다시_보낼_수_있는_시각이_있다() {
        var sisterId = signUp("sister-phone");
        var motherId = signUp("mother-phone");
        var fatherId = signUp("father-phone");
        var familyId = createFamily(sisterId, motherId, fatherId);
        var doseId = saveDose(familyId);
        nudgeService.sendNudge(sisterId, familyId, doseId, nudgeTo(fatherId));
        var sentAt = nudgeRepository.findAll().getFirst().getSentAt();

        var receivers = nudgeService.findReceivers(motherId, familyId);

        assertThat(receivers).extracting(ReceiverToNudge::memberId, ReceiverToNudge::availableAt)
            .containsExactlyInAnyOrder(tuple(sisterId, null), tuple(fatherId, sentAt.plusMinutes(10)));
    }

    @Covers("197:AC-6")
    @Test
    void 구성원이_아닌_회원이_받을_구성원을_보면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = createFamily(signUp("sister-phone"));
        var strangerId = signUp("stranger-phone");

        assertRejected(() -> nudgeService.findReceivers(strangerId, familyId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    private static NewNudge nudgeTo(Long... receiverIds) {
        return NewNudge.of(List.of(receiverIds), NudgePhrase.TAKE_CARE);
    }

    private Long signUp(String fcmToken) {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        var login = refreshTokenRepository
            .saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash("login-of-" + fcmToken)));
        deviceTokenRepository.saveAndFlush(DeviceToken.register(login.getId(), fcmToken));

        return memberId;
    }

    private Long createFamily(Long leaderId, Long... memberIds) {
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        for (Long memberId : memberIds) {
            familyMemberManager.join(familyId, memberId);
        }

        return familyId;
    }

    /** 지금 잔소리를 보낼 수 있는 복용이다. */
    private Long saveDose(Long familyId) {
        var petId = PetFixture.savePet(petRepository, familyId, "콩이").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        var now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);

        return DoseFixture.saveDose(doseRepository, prescriptionId, now).getId();
    }

}
