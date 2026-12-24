package com.yakmeogeotgae.notification.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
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
import com.yakmeogeotgae.notification.FakePushClient.Push;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.notification.domain.Notification;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.AsyncTasks;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
@RequiredArgsConstructor
class DoseReminderNotifierTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 17);

    private final DoseReminderNotifier doseReminderNotifier;
    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final FakePushClient pushClient;
    private final AsyncTasks asyncTasks;
    private final ThreadPoolTaskExecutor doseReminderExecutor;
    private final DoseRepository doseRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final MemberRepository memberRepository;
    private final DeviceTokenRepository deviceTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Covers("195:AC-1")
    @Test
    void 예정_시각이_된_복용이_하나이면_가족_전원의_기기로_그_복용의_알림이_하나_간다() {
        var sisterId = signUp("누나", "sister-phone");
        var familyId = createFamily(sisterId, "우리 가족");
        familyMemberManager.join(familyId, signUp("엄마", "mother-phone"));
        familyMemberManager.join(familyId, signUp("아빠", "father-phone"));
        var eight = DATE.atTime(8, 0);
        var doseId = saveDose(savePet(familyId, "콩이"), saveMedicine(familyId, "넥스가드"), eight);

        doseReminderNotifier.notifyReminders(eight);

        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).singleElement().satisfies(push -> {
            assertThat(push.notification()).isEqualTo(
                Notification.doseDue(familyId, "우리 가족", eight, doseId, "콩이", "넥스가드", BigDecimal.ONE, "정")
            );
            assertThat(push.fcmTokens())
                .containsExactlyInAnyOrder("sister-phone", "mother-phone", "father-phone");
        });
    }

    @Covers({"195:AC-2", "R-NOTI-7"})
    @Test
    void 한_가족에서_예정_시각이_같은_복용은_반려동물과_약이_달라도_알림_하나로_간다() {
        var familyId = createFamily(signUp("누나", "sister-phone"), "우리 가족");
        var kongi = savePet(familyId, "콩이");
        var nexgard = saveMedicine(familyId, "넥스가드");
        var eight = DATE.atTime(8, 0);
        saveDose(kongi, nexgard, eight);
        saveDose(kongi, saveMedicine(familyId, "아포퀠"), eight);
        saveDose(savePet(familyId, "보리"), nexgard, eight);

        doseReminderNotifier.notifyReminders(eight);

        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).extracting(Push::notification)
            .containsExactly(Notification.dosesDue(familyId, "우리 가족", eight, 3));
    }

    @Covers({"195:AC-5", "195:AC-7", "R-NOTI-7"})
    @Test
    void 놓침이_되는_복용과_예정_시각이_된_복용이_함께_있으면_알림이_하나씩_따로_간다() {
        var familyId = createFamily(signUp("누나", "sister-phone"), "우리 가족");
        var kongi = savePet(familyId, "콩이");
        var now = DATE.atTime(9, 1);
        saveDose(kongi, saveMedicine(familyId, "아포퀠"), DATE.atTime(8, 0));
        var dueId = saveDose(kongi, saveMedicine(familyId, "넥스가드"), now);

        doseReminderNotifier.notifyReminders(now);

        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).extracting(Push::notification)
            .containsExactlyInAnyOrder(
                Notification.dosesMissed(familyId, "우리 가족", DATE.atTime(8, 0), 1),
                Notification.doseDue(familyId, "우리 가족", now, dueId, "콩이", "넥스가드", BigDecimal.ONE, "정")
            );
    }

    @Covers({"195:AC-13", "R-NOTI-7"})
    @Test
    void 두_가족에_예정_시각이_같은_복용이_있으면_두_가족에_속한_회원에게만_가족마다_하나씩_두_알림이_간다() {
        var motherId = signUp("엄마", "mother-phone");
        var familyId = createFamily(signUp("누나", "sister-phone"), "우리 가족");
        familyMemberManager.join(familyId, motherId);
        var otherFamilyId = createFamily(signUp("할머니", "grandmother-phone"), "할머니네");
        familyMemberManager.join(otherFamilyId, motherId);
        var eight = DATE.atTime(8, 0);
        saveDose(savePet(familyId, "콩이"), saveMedicine(familyId, "넥스가드"), eight);
        saveDose(savePet(otherFamilyId, "나비"), saveMedicine(otherFamilyId, "아포퀠"), eight);

        doseReminderNotifier.notifyReminders(eight);

        asyncTasks.awaitAll();
        assertThat(pushClient.pushes())
            .extracting(push -> push.notification().title(), push -> sorted(push.fcmTokens()))
            .containsExactlyInAnyOrder(
                tuple("우리 가족", List.of("mother-phone", "sister-phone")),
                tuple("할머니네", List.of("grandmother-phone", "mother-phone"))
            );
    }

    @Covers("195:AC-14")
    @Test
    void 한_가족의_알림을_보내다_실패해도_다른_가족의_알림은_가고_실패한_가족의_id를_로그에_남긴다(CapturedOutput output) {
        var familyId = createFamily(signUp("누나", "sister-phone"), "우리 가족");
        var otherFamilyId = createFamily(signUp("할머니", "grandmother-phone"), "할머니네");
        var eight = DATE.atTime(8, 0);
        var failedId = saveDose(savePet(familyId, "콩이"), saveMedicine(familyId, "넥스가드"), eight);
        saveDose(savePet(otherFamilyId, "나비"), saveMedicine(otherFamilyId, "아포퀠"), eight);
        pushClient.failTo("sister-phone");

        doseReminderNotifier.notifyReminders(eight);

        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).extracting(push -> push.notification().title())
            .containsExactly("할머니네");
        assertThat(output.getOut().lines())
            .filteredOn(line -> line.contains("비동기 작업 실패"))
            .singleElement(STRING)
            .contains("ERROR", "DoseReminderSender", "args=[" + familyId + ",", "doseId=" + failedId)
            .doesNotContain("콩이", "넥스가드");
    }

    @Test
    void 대기열이_가득_차면_확인은_보내기를_기다리지_않고_끝나고_알림은_버려지고_로그를_남긴다(CapturedOutput output) throws Exception {
        var familyId = createFamily(signUp("누나", "sister-phone"), "우리 가족");
        var eight = DATE.atTime(8, 0);
        saveDose(savePet(familyId, "콩이"), saveMedicine(familyId, "넥스가드"), eight);
        var release = new CountDownLatch(1);
        var running = new CountDownLatch(10);
        for (int i = 0; i < 10; i++) {
            doseReminderExecutor.submit(() -> {
                running.countDown();
                return release.await(10, TimeUnit.SECONDS);
            });
        }
        running.await(10, TimeUnit.SECONDS);
        for (int i = 0; i < 1000; i++) {
            doseReminderExecutor.submit(() -> release.await(10, TimeUnit.SECONDS));
        }

        doseReminderNotifier.notifyReminders(eight);

        asyncTasks.forgetDiscarded();
        release.countDown();
        asyncTasks.awaitAll();
        assertThat(pushClient.pushes()).isEmpty();
        assertThat(output).containsOnlyOnce("알림 작업 버림");
    }

    private static List<String> sorted(List<String> fcmTokens) {
        return fcmTokens.stream()
            .sorted()
            .toList();
    }

    private Long signUp(String nickname, String fcmToken) {
        var memberId = memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname(nickname)
                .create()
        ).getId();
        var login = refreshTokenRepository
            .saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash("login-of-" + fcmToken)));
        deviceTokenRepository.saveAndFlush(DeviceToken.register(login.getId(), fcmToken));

        return memberId;
    }

    private Long createFamily(Long leaderId, String name) {
        return familyManager.create(leaderId, name).getId();
    }

    private Long savePet(Long familyId, String name) {
        return PetFixture.savePet(petRepository, familyId, name).getId();
    }

    private Long saveMedicine(Long familyId, String name) {
        return medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .name(name)
                .create()
        ).getId();
    }

    private Long saveDose(Long petId, Long medicineId, LocalDateTime scheduledAt) {
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();

        return DoseFixture.saveDose(doseRepository, prescriptionId, scheduledAt).getId();
    }

}
