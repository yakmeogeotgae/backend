package com.yakmeogeotgae.medication.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.dto.command.NewPrescription;
import com.yakmeogeotgae.medication.dto.command.NewPrescription.NewDoseTime;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.implement.PetManager;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class PrescriptionCleanerTest {

    private final PrescriptionCleaner prescriptionCleaner;

    private final PrescriptionManager prescriptionManager;

    private final PrescriptionRepository prescriptionRepository;

    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;

    private final DoseRepository doseRepository;

    private final DoseRecordRepository doseRecordRepository;

    private final MedicineRepository medicineRepository;
    private final PetManager petManager;
    private final PetRepository petRepository;

    private final FamilyRepository familyRepository;

    private final MemberRepository memberRepository;

    @Test
    void 반려동물을_삭제하면_그_반려동물의_모든_처방과_복용_시각과_복용만_삭제_상태가_되고_기록이_있는_다른_반려동물의_것은_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var heart = prescribe(familyId, bori);
        var joint = prescribe(familyId, bori);
        var nabis = prescribe(familyId, nabi);
        DoseFixture.saveDose(doseRepository, heart, LocalDateTime.now().minusDays(1));
        saveGivenDose(nabis);

        petManager.delete(familyId, bori);

        assertThat(petRepository.findAll())
            .extracting(Pet::getId, Pet::isDeleted)
            .containsExactlyInAnyOrder(tuple(bori, true), tuple(nabi, false));
        assertThat(prescriptionRepository.findAll())
            .extracting(Prescription::getId, Prescription::isDeleted)
            .containsExactlyInAnyOrder(tuple(heart, true), tuple(joint, true), tuple(nabis, false));
        assertThat(prescriptionDoseTimeRepository.findAll())
            .extracting(PrescriptionDoseTime::getPrescriptionId, PrescriptionDoseTime::isDeleted)
            .containsExactlyInAnyOrder(tuple(heart, true), tuple(joint, true), tuple(nabis, false));
        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId, Dose::isDeleted)
            .containsExactlyInAnyOrder(tuple(heart, true), tuple(nabis, false));
    }

    @Test
    void 끝나는_날이_지난_처방만_종료되고_오늘이거나_없는_처방과_이미_종료했거나_삭제한_처방은_그대로다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var yesterday = LocalDate.now().minusDays(1);
        var past = savePrescription(familyId, petId, yesterday);
        var endsToday = savePrescription(familyId, petId, LocalDate.now());
        var endless = savePrescription(familyId, petId, null);
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .startDate(yesterday)
                .endDate(yesterday)
                .ended()
                .create()
        );
        var deleted = savePrescription(familyId, petId, yesterday);
        deleted.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(deleted);
        var before = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        prescriptionCleaner.endAllPastEndDate();

        assertThat(prescriptionRepository.findById(past.getId())).get().satisfies(prescription -> {
            assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ENDED);
            assertThat(prescription.getEndedAt()).isBetween(before, LocalDateTime.now());
            assertThat(prescription.isDeleted()).isFalse();
        });
        assertThat(prescriptionRepository.findAll())
            .filteredOn(prescription -> !prescription.getId().equals(past.getId()))
            .extracting(Prescription::getId, Prescription::getProgressStatus, Prescription::getEndedAt)
            .containsExactlyInAnyOrder(
                tuple(endsToday.getId(), PrescriptionProgressStatus.ACTIVE, null),
                tuple(endless.getId(), PrescriptionProgressStatus.ACTIVE, null),
                tuple(ended.getId(), PrescriptionProgressStatus.ENDED, ended.getEndedAt()),
                tuple(deleted.getId(), PrescriptionProgressStatus.ACTIVE, null)
            );
    }

    @Test
    void 반려동물을_별로_보내면_그_반려동물의_진행_중인_처방만_모두_별로_보낸_시각에_종료되고_처방과_복용_시각은_삭제되지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var heart = prescribe(familyId, bori);
        var joint = prescribe(familyId, bori);
        var nabis = prescribe(familyId, nabi);
        var ended = saveEndedPrescription(familyId, bori);

        petManager.sendToStar(familyId, bori);

        var sentToStarAt = petRepository.findById(bori).orElseThrow().getSentToStarAt();
        assertThat(prescriptionRepository.findAll())
            .extracting(
                Prescription::getId,
                Prescription::getProgressStatus,
                Prescription::getEndedAt,
                Prescription::isDeleted
            )
            .containsExactlyInAnyOrder(
                tuple(heart, PrescriptionProgressStatus.ENDED, sentToStarAt, false),
                tuple(joint, PrescriptionProgressStatus.ENDED, sentToStarAt, false),
                tuple(nabis, PrescriptionProgressStatus.ACTIVE, null, false),
                tuple(ended.getId(), PrescriptionProgressStatus.ENDED, ended.getEndedAt(), false)
            );
        assertThat(prescriptionDoseTimeRepository.findAll()).hasSize(3)
            .allSatisfy(doseTime -> assertThat(doseTime.isDeleted()).isFalse());
    }

    @Covers("132:AC-4")
    @Test
    void 별로_보낼_때_처방이_종료된_반려동물을_되돌려도_처방은_종료_상태다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()));
        petManager.sendToStar(familyId, petId);

        petManager.bringBack(familyId, petId);

        assertThat(prescriptionRepository.findAll()).singleElement()
            .extracting(Prescription::getProgressStatus)
            .isEqualTo(PrescriptionProgressStatus.ENDED);
    }

    @Test
    void 반려동물을_별로_보내면_먼저_종료한_처방의_것까지_그_반려동물의_아직_먹이지_않은_복용만_삭제_상태가_된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var boris = prescribe(familyId, bori);
        var ended = saveEndedPrescription(familyId, bori).getId();
        var nabis = prescribe(familyId, nabi);
        DoseFixture.saveDose(doseRepository, boris, LocalDateTime.now());
        DoseFixture.saveDose(doseRepository, ended, LocalDateTime.now());
        DoseFixture.saveDose(doseRepository, nabis, LocalDateTime.now());

        petManager.sendToStar(familyId, bori);

        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId, Dose::isDeleted)
            .containsExactlyInAnyOrder(tuple(boris, true), tuple(ended, true), tuple(nabis, false));
    }

    @Test
    void 종료한_처방에만_기록이_있어도_반려동물을_삭제하면_거절하고_반려동물과_처방과_복용_시각과_복용과_기록이_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        prescribe(familyId, petId);
        var ended = prescribe(familyId, petId);
        saveGivenDose(ended);
        prescriptionManager.end(petId, ended);

        assertRejected(() -> petManager.delete(familyId, petId), ErrorCode.PET_HAS_RECORDS);

        assertThat(petRepository.findAll()).extracting(Pet::isDeleted)
            .containsExactly(false);
        assertThat(prescriptionRepository.findAll()).extracting(Prescription::isDeleted)
            .containsExactly(false, false);
        assertThat(prescriptionDoseTimeRepository.findAll()).extracting(PrescriptionDoseTime::isDeleted)
            .containsExactly(false, false);
        assertThat(doseRepository.findAll()).extracting(Dose::isDeleted)
            .containsExactly(false);
        assertThat(doseRecordRepository.findAll()).extracting(DoseRecord::isDeleted)
            .containsExactly(false);
    }

    private Long prescribe(Long familyId, Long petId) {
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);

        return prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
    }

    private Prescription savePrescription(Long familyId, Long petId, LocalDate endDate) {
        return prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .startDate(LocalDate.now().minusDays(3))
                .endDate(endDate)
                .create()
        );
    }

    private Prescription saveEndedPrescription(Long familyId, Long petId) {
        return prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .ended()
                .create()
        );
    }

    private void saveGivenDose(Long prescriptionId) {
        var dose = DoseFixture.saveDose(doseRepository, prescriptionId, LocalDateTime.now());
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        DoseFixture.saveRecord(doseRecordRepository, dose, recorderId);
    }

    private NewPrescription dailyPrescription(Long medicineId) {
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

}
