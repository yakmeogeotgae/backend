package com.yakmeogeotgae.medication.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class PrescriptionReaderTest {

    private final PrescriptionReader prescriptionReader;
    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers("123:AC-4")
    @Test
    void 처방의_복용_시각을_찾으면_그_처방의_시각과_양이_이른_시각부터_돌아온다() {
        var familyId = saveFamily();
        var medicineId = saveMedicine(familyId);
        var bori = savePrescription(savePet(familyId, "보리"), medicineId);
        var nabi = savePrescription(savePet(familyId, "나비"), medicineId);
        var evening = new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"));
        var morning = new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0"));
        prescriptionDoseTimeRepository.saveAllAndFlush(
            List.of(
                PrescriptionDoseTime.of(bori, evening),
                PrescriptionDoseTime.of(bori, morning),
                PrescriptionDoseTime.of(nabi, new DoseTime(LocalTime.of(12, 0), new BigDecimal("2.0")))
            )
        );

        var doseTimes = prescriptionReader.findDoseTimes(bori);

        assertThat(doseTimes).containsExactly(morning, evening);
    }

    @Test
    void 반려동물의_진행_중인_처방을_찾는다() {
        var familyId = saveFamily();
        var petId = savePet(familyId, "보리");
        var prescriptionId = savePrescription(petId, saveMedicine(familyId));

        var found = prescriptionReader.findActive(petId, prescriptionId);

        assertThat(found.getId()).isEqualTo(prescriptionId);
    }

    @Covers("126:AC-6")
    @Test
    void 없는_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var petId = savePet(saveFamily(), "보리");

        assertRejectedAsNotFound(() -> prescriptionReader.findActive(petId, 999L));
    }

    @Covers("126:AC-6")
    @Test
    void 삭제한_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = saveFamily();
        var petId = savePet(familyId, "보리");
        var deleted = PrescriptionFixture.prescription()
            .petId(petId)
            .medicineId(saveMedicine(familyId))
            .create();
        deleted.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(deleted);

        assertRejectedAsNotFound(() -> prescriptionReader.findActive(petId, deleted.getId()));
    }

    @Covers("126:AC-6")
    @Test
    void 다른_반려동물의_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = saveFamily();
        var bori = savePet(familyId, "보리");
        var nabiPrescriptionId = savePrescription(savePet(familyId, "나비"), saveMedicine(familyId));

        assertRejectedAsNotFound(() -> prescriptionReader.findActive(bori, nabiPrescriptionId));
    }

    @Covers("126:AC-3")
    @Test
    void 종료한_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = saveFamily();
        var petId = savePet(familyId, "보리");
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(saveMedicine(familyId))
                .ended()
                .create()
        );

        assertRejectedAsNotFound(() -> prescriptionReader.findActive(petId, ended.getId()));
    }

    @Test
    void 반려동물의_처방_하나를_찾는다() {
        var familyId = saveFamily();
        var petId = savePet(familyId, "보리");
        var prescriptionId = savePrescription(petId, saveMedicine(familyId));

        var prescription = prescriptionReader.findOfPet(petId, prescriptionId);

        assertThat(prescription.getId()).isEqualTo(prescriptionId);
    }

    @Covers("128:AC-5")
    @Test
    void 반려동물의_처방_중에_없는_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var petId = savePet(saveFamily(), "보리");

        assertRejectedAsNotFound(() -> prescriptionReader.findOfPet(petId, 999L));
    }

    @Covers("128:AC-5")
    @Test
    void 반려동물의_처방_중에_삭제한_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = saveFamily();
        var petId = savePet(familyId, "보리");
        var prescription = PrescriptionFixture.prescription()
            .petId(petId)
            .medicineId(saveMedicine(familyId))
            .create();
        prescription.delete(LocalDateTime.now());
        var prescriptionId = prescriptionRepository.saveAndFlush(prescription).getId();

        assertRejectedAsNotFound(() -> prescriptionReader.findOfPet(petId, prescriptionId));
    }

    @Covers("128:AC-5")
    @Test
    void 반려동물의_처방_중에_다른_반려동물의_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = saveFamily();
        var bori = savePet(familyId, "보리");
        var nabi = savePet(familyId, "나비");
        var nabisPrescriptionId = savePrescription(nabi, saveMedicine(familyId));

        assertRejectedAsNotFound(() -> prescriptionReader.findOfPet(bori, nabisPrescriptionId));
    }

    private void assertRejectedAsNotFound(ThrowingCallable call) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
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

    private Long savePet(Long familyId, String name) {
        return petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .name(name)
                .create()
        ).getId();
    }

    private Long saveFamily() {
        Long leaderId = memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();

        return familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(leaderId)
                .create()
        ).getId();
    }

}
