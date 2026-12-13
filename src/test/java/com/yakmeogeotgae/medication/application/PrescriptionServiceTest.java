package com.yakmeogeotgae.medication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.medication.input.NewPrescription;
import com.yakmeogeotgae.medication.input.NewPrescription.NewDoseTime;
import com.yakmeogeotgae.medication.input.UpdatePrescription;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.implement.PetManager;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class PrescriptionServiceTest {

    private final PrescriptionService prescriptionService;

    private final PrescriptionRepository prescriptionRepository;

    private final MedicineRepository medicineRepository;

    private final PetRepository petRepository;

    private final FamilyManager familyManager;

    private final PetManager petManager;

    private final MemberRepository memberRepository;

    private final JdbcTemplate jdbcTemplate;

    @Covers("123:AC-1")
    @Test
    void 가족장이_반려동물에게_가족의_약을_걸면_처방이_그_반려동물과_약을_가리키고_복용_시각이_함께_돌아온다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = savePet(familyId);
        var medicineId = saveMedicine(familyId);

        var prescribed = prescriptionService.prescribe(leaderId, familyId, petId, newPrescription(medicineId));

        assertThat(prescribed.prescription().getPetId()).isEqualTo(petId);
        assertThat(prescribed.prescription().getMedicineId()).isEqualTo(medicineId);
        assertThat(prescribed.doseTimes()).containsExactly(new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0")));
        assertThat(prescriptionRepository.count()).isOne();
    }

    @Covers("123:AC-1")
    @Test
    void 가족장이_아닌_구성원도_반려동물에게_가족의_약을_걸면_처방이_그_반려동물과_약을_가리킨다() {
        var familyId = createFamily(saveMember());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var petId = savePet(familyId);
        var medicineId = saveMedicine(familyId);

        var prescribed = prescriptionService.prescribe(memberId, familyId, petId, newPrescription(medicineId));

        assertThat(prescribed.prescription().getPetId()).isEqualTo(petId);
        assertThat(prescribed.prescription().getMedicineId()).isEqualTo(medicineId);
        assertThat(prescriptionRepository.count()).isOne();
    }

    @Covers("123:AC-12")
    @Test
    void 구성원이_아닌_회원이_처방을_걸면_리소스를_찾을_수_없다고_거절하고_처방이_남지_않는다() {
        var familyId = createFamily(saveMember());
        var outsiderId = saveMember();
        var petId = savePet(familyId);
        var medicineId = saveMedicine(familyId);

        assertRejectedAsNotFound(
            () -> prescriptionService.prescribe(outsiderId, familyId, petId, newPrescription(medicineId))
        );
        assertThat(prescriptionRepository.count()).isZero();
    }

    @Covers("123:AC-13")
    @Test
    void 별로_보낸_반려동물에게_처방을_걸면_리소스를_찾을_수_없다고_거절하고_처방이_남지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var inStarPetId = petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .inStar()
                .create()
        ).getId();
        var medicineId = saveMedicine(familyId);

        assertRejectedAsNotFound(
            () -> prescriptionService.prescribe(leaderId, familyId, inStarPetId, newPrescription(medicineId))
        );
        assertThat(prescriptionRepository.count()).isZero();
    }

    @Covers({"123:AC-14", "R-MED-1"})
    @Test
    void 다른_가족의_약을_걸면_리소스를_찾을_수_없다고_거절하고_처방이_남지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = savePet(familyId);
        var othersMedicineId = saveMedicine(createFamily(saveMember()));

        assertRejectedAsNotFound(
            () -> prescriptionService.prescribe(leaderId, familyId, petId, newPrescription(othersMedicineId))
        );
        assertThat(prescriptionRepository.count()).isZero();
    }

    @Covers("125:AC-1")
    @Test
    void 가족장이_처방을_수정하면_수정한_처방과_새_복용_시각이_돌아온다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = savePet(familyId);
        var prescriptionId = prescribe(leaderId, familyId, petId);

        var updated = prescriptionService.updatePrescription(
            leaderId,
            familyId,
            petId,
            updatePrescription(prescriptionId)
        );

        assertThat(updated.prescription().getRepeatRule().repeatType()).isEqualTo(RepeatType.MONTHLY);
        assertThat(updated.doseTimes()).containsExactly(new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5")));
    }

    @Covers("125:AC-1")
    @Test
    void 가족장이_아닌_구성원도_처방을_수정할_수_있다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var petId = savePet(familyId);
        var prescriptionId = prescribe(leaderId, familyId, petId);

        var updated = prescriptionService.updatePrescription(
            memberId,
            familyId,
            petId,
            updatePrescription(prescriptionId)
        );

        assertThat(updated.prescription().getRepeatRule().repeatType()).isEqualTo(RepeatType.MONTHLY);
    }

    @Covers("125:AC-12")
    @Test
    void 구성원이_아닌_회원이_처방을_수정하면_리소스를_찾을_수_없다고_거절하고_처방은_그대로다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = savePet(familyId);
        var prescriptionId = prescribe(leaderId, familyId, petId);
        var outsiderId = saveMember();

        assertRejectedAsNotFound(
            () -> prescriptionService.updatePrescription(
                outsiderId,
                familyId,
                petId,
                updatePrescription(prescriptionId)
            )
        );
        assertUnchanged(prescriptionId);
    }

    @Covers("125:AC-13")
    @Test
    void 별로_보낸_반려동물의_처방을_수정하면_리소스를_찾을_수_없다고_거절하고_처방은_그대로다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = savePet(familyId);
        var prescriptionId = prescribe(leaderId, familyId, petId);
        petManager.sendToStar(familyId, petId);

        assertRejectedAsNotFound(
            () -> prescriptionService.updatePrescription(
                leaderId,
                familyId,
                petId,
                updatePrescription(prescriptionId)
            )
        );
        assertUnchanged(prescriptionId);
    }

    @Covers("125:AC-14")
    @Test
    void 다른_반려동물의_처방을_수정하면_리소스를_찾을_수_없다고_거절하고_처방은_그대로다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var prescriptionId = prescribe(leaderId, familyId, savePet(familyId, "보리"));
        var nabi = savePet(familyId, "나비");

        assertRejectedAsNotFound(
            () -> prescriptionService.updatePrescription(
                leaderId,
                familyId,
                nabi,
                updatePrescription(prescriptionId)
            )
        );
        assertUnchanged(prescriptionId);
    }

    @Covers("126:AC-1")
    @Test
    void 가족장이_반려동물의_처방을_종료하면_처방이_종료_상태가_된다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = savePet(familyId);
        var prescriptionId = savePrescription(petId, saveMedicine(familyId));

        prescriptionService.endPrescription(leaderId, familyId, petId, prescriptionId);

        assertProgressStatus(prescriptionId, PrescriptionProgressStatus.ENDED);
    }

    @Covers("126:AC-1")
    @Test
    void 가족장이_아닌_구성원도_반려동물의_처방을_종료한다() {
        var familyId = createFamily(saveMember());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var petId = savePet(familyId);
        var prescriptionId = savePrescription(petId, saveMedicine(familyId));

        prescriptionService.endPrescription(memberId, familyId, petId, prescriptionId);

        assertProgressStatus(prescriptionId, PrescriptionProgressStatus.ENDED);
    }

    @Covers("126:AC-4")
    @Test
    void 구성원이_아닌_회원이_처방을_종료하면_리소스를_찾을_수_없다고_거절하고_처방은_진행_중이다() {
        var familyId = createFamily(saveMember());
        var outsiderId = saveMember();
        var petId = savePet(familyId);
        var prescriptionId = savePrescription(petId, saveMedicine(familyId));

        assertRejectedAsNotFound(
            () -> prescriptionService.endPrescription(outsiderId, familyId, petId, prescriptionId)
        );
        assertProgressStatus(prescriptionId, PrescriptionProgressStatus.ACTIVE);
    }

    @Covers("126:AC-5")
    @Test
    void 별로_보낸_반려동물의_처방을_종료하면_리소스를_찾을_수_없다고_거절하고_처방은_진행_중이다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var inStarPetId = petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .inStar()
                .create()
        ).getId();
        var prescriptionId = savePrescription(inStarPetId, saveMedicine(familyId));

        assertRejectedAsNotFound(
            () -> prescriptionService.endPrescription(leaderId, familyId, inStarPetId, prescriptionId)
        );
        assertProgressStatus(prescriptionId, PrescriptionProgressStatus.ACTIVE);
    }

    private void assertProgressStatus(Long prescriptionId, PrescriptionProgressStatus expected) {
        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .extracting(Prescription::getProgressStatus)
            .isEqualTo(expected);
    }

    @Covers("128:AC-1")
    @Test
    void 가족장이_반려동물의_처방을_삭제하면_처방이_삭제_상태가_된다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var petId = savePet(familyId);
        var prescriptionId = prescribe(leaderId, familyId, petId);

        prescriptionService.deletePrescription(leaderId, familyId, petId, prescriptionId);

        assertThat(prescriptionRepository.findById(prescriptionId))
            .hasValueSatisfying(prescription -> assertThat(prescription.isDeleted()).isTrue());
    }

    @Covers("128:AC-1")
    @Test
    void 가족장이_아닌_구성원도_반려동물의_처방을_삭제하면_처방이_삭제_상태가_된다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var petId = savePet(familyId);
        var prescriptionId = prescribe(leaderId, familyId, petId);

        prescriptionService.deletePrescription(memberId, familyId, petId, prescriptionId);

        assertThat(prescriptionRepository.findById(prescriptionId))
            .hasValueSatisfying(prescription -> assertThat(prescription.isDeleted()).isTrue());
    }

    @Covers("128:AC-3")
    @Test
    void 구성원이_아닌_회원이_처방을_삭제하면_리소스를_찾을_수_없다고_거절하고_처방이_남는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var outsiderId = saveMember();
        var petId = savePet(familyId);
        var prescriptionId = prescribe(leaderId, familyId, petId);

        assertRejectedAsNotFound(
            () -> prescriptionService.deletePrescription(outsiderId, familyId, petId, prescriptionId)
        );
        assertThat(prescriptionRepository.findById(prescriptionId))
            .hasValueSatisfying(prescription -> assertThat(prescription.isActive()).isTrue());
    }

    private Long prescribe(Long memberId, Long familyId, Long petId) {
        return prescriptionService.prescribe(memberId, familyId, petId, newPrescription(saveMedicine(familyId)))
            .prescription()
            .getId();
    }

    private UpdatePrescription updatePrescription(Long prescriptionId) {
        return UpdatePrescription.of(
            prescriptionId,
            RepeatType.MONTHLY,
            null,
            null,
            15,
            null,
            List.of(NewDoseTime.of(LocalTime.of(20, 0), new BigDecimal("0.5"))),
            null
        );
    }

    private void assertUnchanged(Long prescriptionId) {
        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .satisfies(
                prescription -> assertThat(prescription.getRepeatRule().repeatType()).isEqualTo(RepeatType.DAILY)
            );
    }

    private void assertRejectedAsNotFound(ThrowingCallable call) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    private NewPrescription newPrescription(Long medicineId) {
        return NewPrescription.of(
            medicineId,
            RepeatType.DAILY,
            null,
            null,
            null,
            List.of(NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE)),
            LocalDate.now().plusDays(1),
            null
        );
    }

    private Long savePrescription(Long petId, Long medicineId) {
        return prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(medicineId)
                .create()
        ).getId();
    }

    private Long saveMedicine(Long familyId) {
        return medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .create()
        ).getId();
    }

    private Long savePet(Long familyId) {
        return petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .create()
        ).getId();
    }

    private Long savePet(Long familyId, String name) {
        return petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .name(name)
                .create()
        ).getId();
    }

    private Long createFamily(Long leaderId) {
        return familyManager.create(leaderId, "우리 가족").getId();
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

}
