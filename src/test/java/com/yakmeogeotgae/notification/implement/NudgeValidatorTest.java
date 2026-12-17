package com.yakmeogeotgae.notification.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import com.yakmeogeotgae.notification.dto.result.WaitingReceiver;
import com.yakmeogeotgae.notification.fixture.NudgeFixture;
import com.yakmeogeotgae.notification.infrastructure.NudgeReceiverRepository;
import com.yakmeogeotgae.notification.infrastructure.NudgeRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@IntegrationTest
@RequiredArgsConstructor
class NudgeValidatorTest {

    private static final LocalDateTime SCHEDULED_AT = LocalDateTime.of(2026, 12, 17, 8, 0);

    private final NudgeValidator nudgeValidator;
    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final NudgeRepository nudgeRepository;
    private final NudgeReceiverRepository nudgeReceiverRepository;
    private final DoseRepository doseRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final MemberRepository memberRepository;

    @Covers({"196:AC-9", "R-NOTI-4"})
    @ParameterizedTest
    @EnumSource(DoseRecordType.class)
    void 먹였거나_건너뛴_복용이면_먼저_남긴_기록과_함께_거절한다(DoseRecordType type) {
        var record = new DoseRecordSummary(type, new Recorder(5L, "아빠", ProfileIcon.ICON_1), SCHEDULED_AT, null);
        var dose = new DoseToNudge(41L, 3L, SCHEDULED_AT, "콩이", false, record);

        assertRejectedWithData(() -> nudgeValidator.validateDose(dose), ErrorCode.DOSE_ALREADY_RECORDED, record);
    }

    @Covers({"196:AC-11", "R-NOTI-14"})
    @Test
    void 종료한_처방의_복용이면_거절한다() {
        var dose = new DoseToNudge(41L, 3L, SCHEDULED_AT, "콩이", true, null);

        assertRejected(() -> nudgeValidator.validateDose(dose), ErrorCode.NUDGE_PRESCRIPTION_ENDED);
    }

    @Covers({"196:AC-14", "R-NOTI-4"})
    @Test
    void 받는_사람에_구성원이_아닌_회원이_있으면_리소스를_찾을_수_없다고_거절한다() {
        var sisterId = saveMember("누나");
        var fatherId = saveMember("아빠");
        var strangerId = saveMember("모르는 회원");
        var familyId = createFamily(sisterId, fatherId);

        assertRejected(
            () -> nudgeValidator.validateReceivers(familyId, List.of(fatherId, strangerId), SCHEDULED_AT),
            ErrorCode.DEFAULT_NOT_FOUND
        );
    }

    @Covers({"196:AC-20", "R-NOTI-5"})
    @Test
    void 받는_사람_중_대기_중인_구성원이_있으면_그_구성원만_알리고_거절한다() {
        var sisterId = saveMember("누나");
        var fatherId = saveMember("아빠");
        var motherId = saveMember("엄마");
        var familyId = createFamily(sisterId, fatherId, motherId);
        var doseId = saveDose(familyId);
        NudgeFixture
            .saveNudge(nudgeRepository, nudgeReceiverRepository, familyId, doseId, sisterId, fatherId, SCHEDULED_AT);

        assertRejectedWithData(
            () -> nudgeValidator
                .validateReceivers(familyId, List.of(fatherId, motherId), SCHEDULED_AT.plusMinutes(5)),
            ErrorCode.NUDGE_RECEIVER_WAITING,
            List.of(new WaitingReceiver(fatherId, "아빠", SCHEDULED_AT.plusMinutes(10)))
        );
    }

    private static void assertRejectedWithData(
        ThrowingCallable call,
        ErrorCode errorCode,
        Object data
    ) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CustomException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(errorCode);
            assertThat(e.getData()).isEqualTo(data);
        });
    }

    private Long saveMember(String nickname) {
        return memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname(nickname)
                .create()
        ).getId();
    }

    private Long createFamily(Long leaderId, Long... memberIds) {
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        for (Long memberId : memberIds) {
            familyMemberManager.join(familyId, memberId);
        }

        return familyId;
    }

    private Long saveDose(Long familyId) {
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();

        return DoseFixture.saveDose(doseRepository, prescriptionId, SCHEDULED_AT).getId();
    }

}
