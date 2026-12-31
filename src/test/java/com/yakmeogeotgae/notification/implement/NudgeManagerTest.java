package com.yakmeogeotgae.notification.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary.Recorder;
import com.yakmeogeotgae.medication.dto.result.DoseToNudge;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.domain.NudgePhrase;
import com.yakmeogeotgae.notification.domain.NudgeReceiver;
import com.yakmeogeotgae.notification.dto.command.NewNudge;
import com.yakmeogeotgae.notification.infrastructure.NudgeReceiverRepository;
import com.yakmeogeotgae.notification.infrastructure.NudgeRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class NudgeManagerTest {

    private static final LocalDateTime SCHEDULED_AT = LocalDateTime.of(2026, 12, 17, 8, 0);

    private final NudgeManager nudgeManager;
    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final NudgeRepository nudgeRepository;
    private final NudgeReceiverRepository nudgeReceiverRepository;
    private final DoseRepository doseRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final MemberRepository memberRepository;

    @Covers({"196:AC-1", "R-NOTI-4"})
    @Test
    void 잔소리를_보내면_가족과_복용과_보낸_사람과_문구와_보낸_시각과_받는_사람들이_저장된다() {
        var sisterId = MemberFixture.saveMember(memberRepository).getId();
        var motherId = MemberFixture.saveMember(memberRepository).getId();
        var fatherId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = createFamily(sisterId, motherId, fatherId);
        var dose = saveDose(familyId);
        var now = SCHEDULED_AT.plusMinutes(5);

        nudgeManager.send(dose, sisterId, NewNudge.of(List.of(motherId, fatherId), NudgePhrase.TAKE_CARE), now);

        assertThat(nudgeRepository.findAll()).singleElement().satisfies(nudge -> {
            assertThat(nudge.getFamilyId()).isEqualTo(familyId);
            assertThat(nudge.getDoseId()).isEqualTo(dose.doseId());
            assertThat(nudge.getSenderId()).isEqualTo(sisterId);
            assertThat(nudge.getPhrase()).isEqualTo(NudgePhrase.TAKE_CARE);
            assertThat(nudge.getSentAt()).isEqualTo(now);
            assertThat(nudgeReceiverRepository.findAll())
                .allSatisfy(receiver -> assertThat(receiver.getNudgeId()).isEqualTo(nudge.getId()))
                .extracting(NudgeReceiver::getMemberId)
                .containsExactlyInAnyOrder(motherId, fatherId);
        });
    }

    @Covers({"196:AC-19", "196:AC-20", "R-NOTI-5"})
    @Test
    void 대기_중인_구성원과_함께_고른_구성원은_거절된_뒤에도_대기_중이_되지_않는다() {
        var sisterId = MemberFixture.saveMember(memberRepository).getId();
        var motherId = MemberFixture.saveMember(memberRepository).getId();
        var fatherId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = createFamily(sisterId, motherId, fatherId);
        var dose = saveDose(familyId);
        var otherDose = saveDose(familyId);
        nudgeManager
            .send(dose, sisterId, NewNudge.of(List.of(fatherId), NudgePhrase.TIME_TO_GIVE), SCHEDULED_AT);

        assertRejected(
            () -> nudgeManager.send(
                otherDose,
                sisterId,
                NewNudge.of(List.of(fatherId, motherId), NudgePhrase.TIME_TO_GIVE),
                SCHEDULED_AT.plusMinutes(5)
            ),
            ErrorCode.NUDGE_RECEIVER_WAITING
        );

        assertThat(nudgeRepository.count()).isOne();
        assertThat(nudgeReceiverRepository.findAll()).extracting(NudgeReceiver::getMemberId)
            .containsExactly(fatherId);
    }

    @Covers("196:AC-9")
    @Test
    void 이미_기록한_복용이면_예정_시각_전이어도_기록했다고_거절한다() {
        var sisterId = MemberFixture.saveMember(memberRepository).getId();
        var fatherId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = createFamily(sisterId, fatherId);
        var record = new DoseRecordSummary(
            DoseRecordType.GIVEN,
            new Recorder(fatherId, "아빠", ProfileIcon.ICON_1),
            SCHEDULED_AT.minusMinutes(30),
            null
        );
        var dose = new DoseToNudge(saveDose(familyId).doseId(), familyId, SCHEDULED_AT, "콩이", false, record);

        assertRejected(
            () -> nudgeManager.send(
                dose,
                sisterId,
                NewNudge.of(List.of(fatherId), NudgePhrase.TIME_TO_GIVE),
                SCHEDULED_AT.minusMinutes(20)
            ),
            ErrorCode.DOSE_ALREADY_RECORDED
        );
    }

    private Long createFamily(Long leaderId, Long... memberIds) {
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        for (Long memberId : memberIds) {
            familyMemberManager.join(familyId, memberId);
        }

        return familyId;
    }

    private DoseToNudge saveDose(Long familyId) {
        var pet = PetFixture.savePet(petRepository, familyId);
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescription = PrescriptionFixture.savePrescription(prescriptionRepository, pet.getId(), medicineId);
        var dose = DoseFixture.saveDose(doseRepository, prescription.getId(), SCHEDULED_AT);

        return DoseToNudge.of(dose, pet, prescription, null);
    }

}
