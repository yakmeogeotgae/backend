package com.yakmeogeotgae.notification.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.dto.result.ReceiverToNudge;
import com.yakmeogeotgae.notification.dto.result.WaitingReceiver;
import com.yakmeogeotgae.notification.fixture.NudgeFixture;
import com.yakmeogeotgae.notification.infrastructure.NudgeReceiverRepository;
import com.yakmeogeotgae.notification.infrastructure.NudgeRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class NudgeReaderTest {

    private static final LocalDateTime SENT_AT = LocalDateTime.of(2026, 12, 17, 8, 5);

    private final NudgeReader nudgeReader;
    private final NudgeRepository nudgeRepository;
    private final NudgeReceiverRepository nudgeReceiverRepository;
    private final DoseRepository doseRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers({"196:AC-17", "196:AC-20", "R-NOTI-5"})
    @Test
    void 대기_중인_구성원을_찾으면_받은_지_10분이_지나지_않은_구성원만_다시_보낼_수_있는_시각과_함께_있다() {
        var familyId = saveFamily();
        var sisterId = saveMember("누나");
        var fatherId = saveMember("아빠");
        var motherId = saveMember("엄마");
        saveNudge(familyId, sisterId, fatherId);

        var waiting = nudgeReader
            .findWaitingReceivers(familyId, List.of(fatherId, motherId), SENT_AT.plusMinutes(10).minusSeconds(1));

        assertThat(waiting).containsExactly(new WaitingReceiver(fatherId, "아빠", SENT_AT.plusMinutes(10)));
    }

    @Covers({"196:AC-18", "197:AC-3", "R-NOTI-5"})
    @ParameterizedTest
    @ValueSource(strings = {"2026-12-17T08:15:00", "2026-12-17T08:15:01"})
    void 잔소리를_받은_지_10분이_되면_대기_중이_아니다(LocalDateTime now) {
        var familyId = saveFamily();
        var fatherId = saveMember("아빠");
        saveNudge(familyId, saveMember("누나"), fatherId);

        var waiting = nudgeReader.findWaitingReceivers(familyId, List.of(fatherId), now);

        assertThat(waiting).isEmpty();
    }

    @Covers("R-NOTI-5")
    @Test
    void 대기가_끝나기_직전에_찾는_사이_잔소리를_다시_받은_구성원은_나중_잔소리의_다시_보낼_수_있는_시각으로_한_번만_있다() {
        var familyId = saveFamily();
        var sisterId = saveMember("누나");
        var fatherId = saveMember("아빠");
        saveNudge(familyId, sisterId, fatherId, SENT_AT);
        saveNudge(familyId, sisterId, fatherId, SENT_AT.plusMinutes(10));

        var waiting = nudgeReader
            .findWaitingReceivers(familyId, List.of(fatherId), SENT_AT.plusMinutes(10).minusSeconds(1));

        assertThat(waiting).containsExactly(new WaitingReceiver(fatherId, "아빠", SENT_AT.plusMinutes(20)));
    }

    @Covers({"196:AC-21", "197:AC-4", "R-NOTI-5"})
    @Test
    void 다른_가족에서_잔소리를_받은_구성원은_이_가족에서_대기_중이_아니다() {
        var familyId = saveFamily();
        var fatherId = saveMember("아빠");
        saveNudge(saveFamily(), saveMember("할머니"), fatherId);

        var waiting = nudgeReader.findWaitingReceivers(familyId, List.of(fatherId), SENT_AT.plusMinutes(5));

        assertThat(waiting).isEmpty();
    }

    @Covers({"197:AC-1", "R-NOTI-4"})
    @Test
    void 잔소리를_받을_구성원을_찾으면_보내는_회원을_뺀_구성원이_닉네임과_프로필_아이콘과_함께_있다() {
        var familyId = saveFamily();
        var sisterId = joinFamily(familyId, "누나", ProfileIcon.ICON_1);
        var motherId = joinFamily(familyId, "엄마", ProfileIcon.ICON_2);
        var fatherId = joinFamily(familyId, "아빠", ProfileIcon.ICON_3);

        var receivers = nudgeReader.findReceivers(familyId, sisterId, SENT_AT);

        assertThat(receivers).containsExactlyInAnyOrder(
            new ReceiverToNudge(motherId, "엄마", "ICON_2", null),
            new ReceiverToNudge(fatherId, "아빠", "ICON_3", null)
        );
    }

    @Covers({"197:AC-2", "R-NOTI-5"})
    @Test
    void 잔소리를_받을_구성원을_찾으면_대기_중인_구성원에게만_다시_보낼_수_있는_시각이_있다() {
        var familyId = saveFamily();
        var sisterId = joinFamily(familyId, "누나", ProfileIcon.ICON_1);
        var motherId = joinFamily(familyId, "엄마", ProfileIcon.ICON_2);
        var fatherId = joinFamily(familyId, "아빠", ProfileIcon.ICON_3);
        saveNudge(familyId, sisterId, fatherId);

        var receivers = nudgeReader.findReceivers(familyId, motherId, SENT_AT.plusMinutes(10).minusSeconds(1));

        assertThat(receivers).containsExactlyInAnyOrder(
            new ReceiverToNudge(sisterId, "누나", "ICON_1", null),
            new ReceiverToNudge(fatherId, "아빠", "ICON_3", SENT_AT.plusMinutes(10))
        );
    }

    @Covers("197:AC-5")
    @Test
    void 가족에_보내는_회원만_있으면_잔소리를_받을_구성원이_없다() {
        var familyId = saveFamily();
        var sisterId = joinFamily(familyId, "누나", ProfileIcon.ICON_1);

        var receivers = nudgeReader.findReceivers(familyId, sisterId, SENT_AT);

        assertThat(receivers).isEmpty();
    }

    @Covers("R-NOTI-5")
    @Test
    void 대기가_끝나기_직전에_찾는_사이_잔소리를_다시_받은_구성원에게는_나중_잔소리로_다시_보낼_수_있는_시각이_있다() {
        var familyId = saveFamily();
        var sisterId = joinFamily(familyId, "누나", ProfileIcon.ICON_1);
        var motherId = joinFamily(familyId, "엄마", ProfileIcon.ICON_2);
        var fatherId = joinFamily(familyId, "아빠", ProfileIcon.ICON_3);
        saveNudge(familyId, sisterId, fatherId, SENT_AT);
        saveNudge(familyId, sisterId, fatherId, SENT_AT.plusMinutes(10));

        var receivers = nudgeReader.findReceivers(familyId, motherId, SENT_AT.plusMinutes(10).minusSeconds(1));

        assertThat(receivers).contains(new ReceiverToNudge(fatherId, "아빠", "ICON_3", SENT_AT.plusMinutes(20)));
    }

    private Long joinFamily(Long familyId, String nickname, ProfileIcon profileIcon) {
        var memberId = memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname(nickname)
                .profileIcon(profileIcon)
                .create()
        ).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        return memberId;
    }

    private Long saveMember(String nickname) {
        return memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname(nickname)
                .create()
        ).getId();
    }

    private Long saveFamily() {
        return FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
    }

    private void saveNudge(Long familyId, Long senderId, Long receiverId) {
        saveNudge(familyId, senderId, receiverId, SENT_AT);
    }

    private void saveNudge(Long familyId, Long senderId, Long receiverId, LocalDateTime sentAt) {
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        var doseId = DoseFixture.saveDose(doseRepository, prescriptionId, sentAt).getId();

        NudgeFixture
            .saveNudge(nudgeRepository, nudgeReceiverRepository, familyId, doseId, senderId, receiverId, sentAt);
    }

}
