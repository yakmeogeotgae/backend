package com.yakmeogeotgae.notification.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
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

    @Covers({"196:AC-18", "R-NOTI-5"})
    @ParameterizedTest
    @ValueSource(strings = {"2026-12-17T08:15:00", "2026-12-17T08:15:01"})
    void 잔소리를_받은_지_10분이_되면_대기_중이_아니다(LocalDateTime now) {
        var familyId = saveFamily();
        var fatherId = saveMember("아빠");
        saveNudge(familyId, saveMember("누나"), fatherId);

        var waiting = nudgeReader.findWaitingReceivers(familyId, List.of(fatherId), now);

        assertThat(waiting).isEmpty();
    }

    @Covers({"196:AC-21", "R-NOTI-5"})
    @Test
    void 다른_가족에서_잔소리를_받은_구성원은_이_가족에서_대기_중이_아니다() {
        var familyId = saveFamily();
        var fatherId = saveMember("아빠");
        saveNudge(saveFamily(), saveMember("할머니"), fatherId);

        var waiting = nudgeReader.findWaitingReceivers(familyId, List.of(fatherId), SENT_AT.plusMinutes(5));

        assertThat(waiting).isEmpty();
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
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        var doseId = DoseFixture.saveDose(doseRepository, prescriptionId, SENT_AT).getId();

        NudgeFixture
            .saveNudge(nudgeRepository, nudgeReceiverRepository, familyId, doseId, senderId, receiverId, SENT_AT);
    }

}
