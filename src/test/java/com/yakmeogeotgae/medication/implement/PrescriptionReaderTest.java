package com.yakmeogeotgae.medication.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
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

    @Covers({"124:AC-1", "124:AC-2"})
    @Test
    void 반려동물의_처방을_찾으면_진행_중인_처방과_종료한_처방이_돌아오고_삭제한_처방과_다른_반려동물의_처방은_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var active = PrescriptionFixture.savePrescription(prescriptionRepository, bori, medicineId).getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(bori)
                .medicineId(medicineId)
                .ended()
                .create()
        ).getId();
        var deleted = PrescriptionFixture.prescription()
            .petId(bori)
            .medicineId(medicineId)
            .ended()
            .create();
        deleted.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(deleted);
        PrescriptionFixture.savePrescription(prescriptionRepository, nabi, medicineId);

        var prescriptions = prescriptionReader.findByPet(bori);

        assertThat(prescriptions).extracting(Prescription::getId)
            .containsExactlyInAnyOrder(active, ended);
    }

    @Covers({"163:AC-5", "163:AC-9", "163:AC-10", "168:AC-12", "168:AC-13"})
    @Test
    void 반려동물_여럿의_처방을_찾으면_진행_중인_처방과_종료한_처방이_돌아오고_삭제한_처방과_고르지_않은_반려동물의_처방은_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var choco = PetFixture.savePet(petRepository, familyId, "초코").getId();
        var boris = PrescriptionFixture.savePrescription(prescriptionRepository, bori, medicineId).getId();
        var nabis = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(nabi)
                .medicineId(medicineId)
                .ended()
                .create()
        ).getId();
        var deleted = PrescriptionFixture.prescription()
            .petId(bori)
            .medicineId(medicineId)
            .ended()
            .create();
        deleted.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(deleted);
        PrescriptionFixture.savePrescription(prescriptionRepository, choco, medicineId);

        var prescriptions = prescriptionReader.findByPets(List.of(bori, nabi));

        assertThat(prescriptions).extracting(Prescription::getId)
            .containsExactlyInAnyOrder(boris, nabis);
    }

    @Covers("124:AC-1")
    @Test
    void 처방_여럿의_복용_시각을_찾으면_삭제하지_않은_시각이_처방마다_이른_시각부터_묶여_돌아온다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var active = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(medicineId)
                .ended()
                .create()
        ).getId();
        var evening = new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"));
        var morning = new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0"));
        var noon = new DoseTime(LocalTime.of(12, 0), new BigDecimal("2.0"));
        var removed = PrescriptionDoseTime.of(active, noon);
        removed.delete(LocalDateTime.now());
        prescriptionDoseTimeRepository.saveAllAndFlush(
            List.of(
                PrescriptionDoseTime.of(active, evening),
                PrescriptionDoseTime.of(ended, noon),
                PrescriptionDoseTime.of(active, morning),
                removed
            )
        );

        var doseTimes = prescriptionReader.findDoseTimesByPrescription(List.of(active, ended));

        assertThat(doseTimes).isEqualTo(Map.of(active, List.of(morning, evening), ended, List.of(noon)));
    }

    @Covers("123:AC-4")
    @Test
    void 처방의_복용_시각을_찾으면_그_처방의_시각과_양이_이른_시각부터_돌아온다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            PetFixture.savePet(petRepository, familyId, "보리").getId(),
            medicineId
        ).getId();
        var nabi = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            PetFixture.savePet(petRepository, familyId, "나비").getId(),
            medicineId
        ).getId();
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
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();

        var found = prescriptionReader.findActive(petId, prescriptionId);

        assertThat(found.getId()).isEqualTo(prescriptionId);
    }

    @Covers("126:AC-6")
    @Test
    void 없는_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var petId = PetFixture
            .savePet(petRepository, FamilyFixture.saveFamily(memberRepository, familyRepository).getId(), "보리")
            .getId();

        assertRejected(() -> prescriptionReader.findActive(petId, 999L), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("126:AC-6")
    @Test
    void 삭제한_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var deleted = PrescriptionFixture.prescription()
            .petId(petId)
            .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
            .create();
        deleted.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(deleted);

        assertRejected(() -> prescriptionReader.findActive(petId, deleted.getId()), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("126:AC-6")
    @Test
    void 다른_반려동물의_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabiPrescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            PetFixture.savePet(petRepository, familyId, "나비").getId(),
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        )
            .getId();

        assertRejected(() -> prescriptionReader.findActive(bori, nabiPrescriptionId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("126:AC-3")
    @Test
    void 종료한_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .ended()
                .create()
        );

        assertRejected(() -> prescriptionReader.findActive(petId, ended.getId()), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Test
    void 반려동물의_처방_하나를_찾는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();

        var prescription = prescriptionReader.findOfPet(petId, prescriptionId);

        assertThat(prescription.getId()).isEqualTo(prescriptionId);
    }

    @Covers("128:AC-5")
    @Test
    void 반려동물의_처방_중에_없는_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var petId = PetFixture
            .savePet(petRepository, FamilyFixture.saveFamily(memberRepository, familyRepository).getId(), "보리")
            .getId();

        assertRejected(() -> prescriptionReader.findOfPet(petId, 999L), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("128:AC-5")
    @Test
    void 반려동물의_처방_중에_삭제한_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescription = PrescriptionFixture.prescription()
            .petId(petId)
            .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
            .create();
        prescription.delete(LocalDateTime.now());
        var prescriptionId = prescriptionRepository.saveAndFlush(prescription).getId();

        assertRejected(() -> prescriptionReader.findOfPet(petId, prescriptionId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("128:AC-5")
    @Test
    void 반려동물의_처방_중에_다른_반려동물의_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var nabisPrescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            nabi,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();

        assertRejected(() -> prescriptionReader.findOfPet(bori, nabisPrescriptionId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Test
    void 반려동물의_종료한_처방을_찾는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .ended()
                .create()
        );

        var found = prescriptionReader.findEnded(petId, ended.getId());

        assertThat(found.getId()).isEqualTo(ended.getId());
    }

    @Covers("127:AC-9")
    @Test
    void 종료한_처방_중에_없는_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var petId = PetFixture
            .savePet(petRepository, FamilyFixture.saveFamily(memberRepository, familyRepository).getId(), "보리")
            .getId();

        assertRejected(() -> prescriptionReader.findEnded(petId, 999L), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("127:AC-9")
    @Test
    void 종료한_처방_중에_삭제한_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var deleted = PrescriptionFixture.prescription()
            .petId(petId)
            .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
            .ended()
            .create();
        deleted.delete(LocalDateTime.now());
        var prescriptionId = prescriptionRepository.saveAndFlush(deleted).getId();

        assertRejected(() -> prescriptionReader.findEnded(petId, prescriptionId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("127:AC-9")
    @Test
    void 종료한_처방_중에_다른_반려동물의_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabisPrescriptionId = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(PetFixture.savePet(petRepository, familyId, "나비").getId())
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .ended()
                .create()
        ).getId();

        assertRejected(() -> prescriptionReader.findEnded(bori, nabisPrescriptionId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("127:AC-5")
    @Test
    void 종료한_처방_중에_진행_중인_처방을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();

        assertRejected(() -> prescriptionReader.findEnded(petId, prescriptionId), ErrorCode.DEFAULT_NOT_FOUND);
    }

}
