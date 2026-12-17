package com.yakmeogeotgae.notification.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import com.yakmeogeotgae.medication.application.DoseService;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.dto.command.NewDoseRecord;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.FakePushClient;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.AsyncTasks;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
@RequiredArgsConstructor
class DoseGivenNotifierTest {

    private final DoseService doseService;
    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final FakePushClient pushClient;
    private final AsyncTasks asyncTasks;
    private final ThreadPoolTaskExecutor notificationExecutor;
    private final DoseRepository doseRepository;
    private final DoseRecordRepository doseRecordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final MemberRepository memberRepository;
    private final DeviceTokenRepository deviceTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TransactionTemplate transactionTemplate;

    @Covers({"194:AC-1", "194:AC-3", "R-NOTI-1"})
    @Test
    void 먹임을_기록하면_기록한_회원의_기기를_뺀_구성원의_기기로_완료_알림이_간다() {
        var sisterId = signUp("누나", "sister-phone", "sister-tablet");
        var familyId = createFamily(sisterId, "우리 가족");
        familyMemberManager.join(familyId, signUp("엄마", "mother-phone"));
        familyMemberManager.join(familyId, signUp("아빠", "father-phone"));
        var doseId = saveDose(familyId, "콩이", "넥스가드");

        recordGiven(sisterId, familyId, doseId);

        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).singleElement().satisfies(push -> {
            assertThat(push.notification())
                .isEqualTo(Notification.doseGiven(familyId, "우리 가족", "누나", "콩이", "넥스가드"));
            assertThat(push.fcmTokens()).containsExactlyInAnyOrder("mother-phone", "father-phone");
        });
    }

    @Covers("194:AC-5")
    @Test
    void 두_가족에_속한_회원은_기록한_가족의_이름으로_알림을_받고_다른_가족에만_속한_회원은_받지_않는다() {
        var sisterId = signUp("누나", "sister-phone");
        var motherId = signUp("엄마", "mother-phone");
        var grandmotherId = signUp("할머니", "grandmother-phone");
        var familyId = createFamily(sisterId, "우리 가족");
        familyMemberManager.join(familyId, motherId);
        var otherFamilyId = createFamily(grandmotherId, "할머니네");
        familyMemberManager.join(otherFamilyId, motherId);
        var doseId = saveDose(familyId, "콩이", "넥스가드");

        recordGiven(sisterId, familyId, doseId);

        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).singleElement().satisfies(push -> {
            assertThat(push.notification().title()).isEqualTo("우리 가족");
            assertThat(push.fcmTokens()).containsExactly("mother-phone");
        });
    }

    @Covers("194:AC-8")
    @Test
    void 가족에서_나갔거나_내보낸_회원에게는_가지_않는다() {
        var sisterId = signUp("누나", "sister-phone");
        var motherId = signUp("엄마", "mother-phone");
        var leftId = signUp("나간 회원", "left-phone");
        var removedId = signUp("내보낸 회원", "removed-phone");
        var familyId = createFamily(sisterId, "우리 가족");
        familyMemberManager.join(familyId, motherId);
        familyMemberManager.join(familyId, leftId);
        familyMemberManager.join(familyId, removedId);
        familyManager.leaveAll(leftId, Map.of());
        familyMemberManager.remove(familyId, sisterId, removedId);
        var doseId = saveDose(familyId, "콩이", "넥스가드");

        recordGiven(sisterId, familyId, doseId);

        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).singleElement()
            .satisfies(push -> assertThat(push.fcmTokens()).containsExactly("mother-phone"));
    }

    @Covers({"194:AC-10", "202:AC-6"})
    @Test
    void 알림을_보내지_못해도_기록은_남고_로그를_남긴다(CapturedOutput output) {
        var sisterId = signUp("누나", "sister-phone");
        var familyId = createFamily(sisterId, "우리 가족");
        familyMemberManager.join(familyId, signUp("엄마", "mother-phone"));
        var doseId = saveDose(familyId, "콩이", "넥스가드");
        pushClient.fail();

        recordGiven(sisterId, familyId, doseId);

        asyncTasks.awaitAll();
        assertThat(doseRecordRepository.count()).isOne();
        assertThat(output.getOut().lines())
            .filteredOn(line -> line.contains("비동기 작업 실패"))
            .singleElement(STRING)
            .contains("ERROR", "DoseGivenNotifier", "doseId=" + doseId);
    }

    @Covers("202:AC-9")
    @Test
    void 완료_알림의_로그에_먹임을_기록한_요청의_추적_id가_보인다(CapturedOutput output) {
        var sisterId = signUp("누나", "sister-phone");
        var familyId = createFamily(sisterId, "우리 가족");
        familyMemberManager.join(familyId, signUp("엄마", "mother-phone"));
        var doseId = saveDose(familyId, "콩이", "넥스가드");
        pushClient.fail();

        try (var ignored = MDC.putCloseable("traceId", "trace-of-request")) {
            recordGiven(sisterId, familyId, doseId);
        }

        asyncTasks.awaitAll();
        assertThat(output.getOut().lines())
            .filteredOn(line -> line.contains("비동기 작업 실패"))
            .singleElement(STRING)
            .contains("[trace-of-request]");
    }

    @Covers("202:AC-2")
    @Test
    void 대기열이_가득_차면_기록은_남고_알림은_버려지고_로그를_남긴다(CapturedOutput output) throws Exception {
        var sisterId = signUp("누나", "sister-phone");
        var familyId = createFamily(sisterId, "우리 가족");
        familyMemberManager.join(familyId, signUp("엄마", "mother-phone"));
        var doseId = saveDose(familyId, "콩이", "넥스가드");
        var release = new CountDownLatch(1);
        var running = new CountDownLatch(10);
        for (int i = 0; i < 10; i++) {
            notificationExecutor.submit(() -> {
                running.countDown();
                return release.await(10, TimeUnit.SECONDS);
            });
        }
        running.await(10, TimeUnit.SECONDS);
        for (int i = 0; i < 100; i++) {
            notificationExecutor.submit(() -> release.await(10, TimeUnit.SECONDS));
        }

        recordGiven(sisterId, familyId, doseId);

        asyncTasks.forgetDiscarded();
        release.countDown();
        asyncTasks.awaitAll();
        assertThat(doseRecordRepository.count()).isOne();
        assertThat(pushClient.pushes()).isEmpty();
        assertThat(output).containsOnlyOnce("알림 작업 버림");
    }

    @Covers("194:AC-11")
    @Test
    void FCM의_응답이_오지_않아도_먹임의_기록은_기다리지_않고_끝난다() {
        var sisterId = signUp("누나", "sister-phone");
        var familyId = createFamily(sisterId, "우리 가족");
        familyMemberManager.join(familyId, signUp("엄마", "mother-phone"));
        var doseId = saveDose(familyId, "콩이", "넥스가드");
        pushClient.hang();

        recordGiven(sisterId, familyId, doseId);

        assertThat(pushClient.pushes()).isEmpty();
        pushClient.respond();
        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).hasSize(1);
    }

    @Test
    void 먹임의_기록이_저장되지_않으면_알림이_가지_않는다() {
        var sisterId = signUp("누나", "sister-phone");
        var familyId = createFamily(sisterId, "우리 가족");
        familyMemberManager.join(familyId, signUp("엄마", "mother-phone"));
        var doseId = saveDose(familyId, "콩이", "넥스가드");

        transactionTemplate.executeWithoutResult(transaction -> {
            recordGiven(sisterId, familyId, doseId);
            transaction.setRollbackOnly();
        });

        asyncTasks.awaitAll();
        assertThat(doseRecordRepository.count()).isZero();
        assertThat(pushClient.pushes()).isEmpty();
    }

    private Long signUp(String nickname, String... fcmTokens) {
        var memberId = memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname(nickname)
                .create()
        ).getId();
        for (String fcmToken : fcmTokens) {
            var login = refreshTokenRepository
                .saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash("login-of-" + fcmToken)));
            deviceTokenRepository.saveAndFlush(DeviceToken.register(login.getId(), fcmToken));
        }

        return memberId;
    }

    private Long createFamily(Long leaderId, String name) {
        return familyManager.create(leaderId, name).getId();
    }

    /** 지금 기록할 수 있는 복용이다. */
    private Long saveDose(Long familyId, String petName, String medicineName) {
        var petId = PetFixture.savePet(petRepository, familyId, petName).getId();
        var medicineId = medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .name(medicineName)
                .create()
        ).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        var now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);

        return DoseFixture.saveDose(doseRepository, prescriptionId, now).getId();
    }

    private void recordGiven(Long memberId, Long familyId, Long doseId) {
        doseService.recordDose(memberId, familyId, doseId, NewDoseRecord.of(DoseRecordType.GIVEN, null));
    }

}
