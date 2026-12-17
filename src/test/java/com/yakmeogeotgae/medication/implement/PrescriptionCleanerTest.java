package com.yakmeogeotgae.medication.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.DoseTime;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@IntegrationTest
@RequiredArgsConstructor
class PrescriptionCleanerTest {

    private final PrescriptionCleaner prescriptionCleaner;

    private final PrescriptionManager prescriptionManager;

    private final PrescriptionReader prescriptionReader;

    private final PrescriptionRepository prescriptionRepository;

    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;

    private final DoseRepository doseRepository;

    private final DoseRecordRepository doseRecordRepository;

    private final MedicineRepository medicineRepository;
    private final PetManager petManager;
    private final PetRepository petRepository;

    private final FamilyRepository familyRepository;

    private final MemberRepository memberRepository;

    @Covers("133:AC-1")
    @Test
    void 반려동물을_삭제하면_그_반려동물의_모든_처방과_복용_시각이_삭제_상태로_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var heartMedicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var jointMedicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        prescriptionManager.prescribe(petId, heartMedicine, dailyPrescription(heartMedicine.getId()));
        prescriptionManager.prescribe(petId, jointMedicine, dailyPrescription(jointMedicine.getId()));

        petManager.delete(familyId, petId);

        assertThat(prescriptionRepository.findAll()).hasSize(2)
            .allSatisfy(prescription -> assertThat(prescription.isDeleted()).isTrue());
        assertThat(prescriptionDoseTimeRepository.findAll()).hasSize(2)
            .allSatisfy(doseTime -> assertThat(doseTime.isDeleted()).isTrue());
    }

    @Covers("133:AC-2")
    @Test
    void 반려동물을_삭제해도_다른_반려동물의_처방과_복용_시각은_삭제되지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        prescriptionManager.prescribe(bori, medicine, dailyPrescription(medicine.getId()));
        var nabiPrescription = prescriptionManager.prescribe(nabi, medicine, dailyPrescription(medicine.getId()))
            .prescription();

        petManager.delete(familyId, bori);

        assertThat(prescriptionRepository.findById(nabiPrescription.getId()))
            .hasValueSatisfying(prescription -> assertThat(prescription.isDeleted()).isFalse());
        assertThat(prescriptionDoseTimeRepository.findAll())
            .filteredOn(PrescriptionDoseTime::getPrescriptionId, nabiPrescription.getId())
            .singleElement()
            .satisfies(doseTime -> assertThat(doseTime.isDeleted()).isFalse());
    }

    @Covers({"131:AC-1", "R-MED-24"})
    @Test
    void 끝나는_날이_지난_진행_중인_처방은_종료_상태와_종료한_시각이_남고_걸_때의_값은_그대로다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var startDate = LocalDate.now().minusDays(3);
        var endDate = LocalDate.now().minusDays(1);
        var prescriptionId = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .startDate(startDate)
                .endDate(endDate)
                .create()
        ).getId();
        var morning = new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0"));
        prescriptionDoseTimeRepository.saveAndFlush(PrescriptionDoseTime.create(prescriptionId, morning));
        var before = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        prescriptionCleaner.endAllPastEndDate();

        assertThat(prescriptionRepository.findAll()).singleElement().satisfies(prescription -> {
            assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ENDED);
            assertThat(prescription.getEndedAt()).isBetween(before, LocalDateTime.now());
            assertThat(prescription.isDeleted()).isFalse();
            assertThat(prescription.getRepeatRule().repeatType()).isEqualTo(RepeatType.DAILY);
            assertThat(prescription.getStartDate()).isEqualTo(startDate);
            assertThat(prescription.getEndDate()).isEqualTo(endDate);
        });
        assertThat(prescriptionReader.findPrescriptionDoseTimes(List.of(prescriptionId)))
            .extracting(PrescriptionDoseTime::getDoseTime)
            .containsExactly(morning);
    }

    @Covers({"131:AC-2", "R-MED-24"})
    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void 끝나는_날이_오늘이거나_그_뒤인_처방은_진행_중으로_남는다(int daysFromToday) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .endDate(LocalDate.now().plusDays(daysFromToday))
                .create()
        );

        prescriptionCleaner.endAllPastEndDate();

        assertThat(prescriptionRepository.findAll()).singleElement()
            .extracting(Prescription::getProgressStatus)
            .isEqualTo(PrescriptionProgressStatus.ACTIVE);
    }

    @Covers("131:AC-3")
    @Test
    void 끝나는_날이_없는_처방은_진행_중으로_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        );

        prescriptionCleaner.endAllPastEndDate();

        assertThat(prescriptionRepository.findAll()).singleElement()
            .extracting(Prescription::getProgressStatus)
            .isEqualTo(PrescriptionProgressStatus.ACTIVE);
    }

    @Covers("131:AC-4")
    @Test
    void 끝나는_날이_지났어도_이미_종료했거나_삭제한_처방은_그대로다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var startDate = LocalDate.now().minusDays(3);
        var endDate = LocalDate.now().minusDays(1);
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .startDate(startDate)
                .endDate(endDate)
                .ended()
                .create()
        );
        var deleted = PrescriptionFixture.prescription()
            .petId(petId)
            .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
            .startDate(startDate)
            .endDate(endDate)
            .create();
        deleted.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(deleted);

        prescriptionCleaner.endAllPastEndDate();

        assertThat(prescriptionRepository.findAll())
            .extracting(Prescription::getId, Prescription::getProgressStatus, Prescription::getEndedAt)
            .containsExactlyInAnyOrder(
                tuple(ended.getId(), PrescriptionProgressStatus.ENDED, ended.getEndedAt()),
                tuple(deleted.getId(), PrescriptionProgressStatus.ACTIVE, null)
            );
    }

    @Covers({"132:AC-1", "R-PET-4"})
    @Test
    void 반려동물을_별로_보내면_진행_중인_처방이_모두_별로_보낸_시각에_종료되고_처방과_복용_시각은_삭제되지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var heartMedicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var jointMedicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        prescriptionManager.prescribe(petId, heartMedicine, dailyPrescription(heartMedicine.getId()));
        prescriptionManager.prescribe(petId, jointMedicine, dailyPrescription(jointMedicine.getId()));

        petManager.sendToStar(familyId, petId);

        var sentToStarAt = petRepository.findById(petId).orElseThrow().getSentToStarAt();
        assertThat(prescriptionRepository.findAll()).hasSize(2).allSatisfy(prescription -> {
            assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ENDED);
            assertThat(prescription.getEndedAt()).isEqualTo(sentToStarAt);
            assertThat(prescription.isDeleted()).isFalse();
        });
        assertThat(prescriptionDoseTimeRepository.findAll()).hasSize(2)
            .allSatisfy(doseTime -> assertThat(doseTime.isDeleted()).isFalse());
    }

    @Covers("132:AC-2")
    @Test
    void 반려동물을_별로_보내도_이미_종료한_처방의_종료한_시각은_바뀌지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .ended()
                .create()
        );

        petManager.sendToStar(familyId, petId);

        assertThat(prescriptionRepository.findAll()).singleElement()
            .extracting(Prescription::getEndedAt)
            .isEqualTo(ended.getEndedAt());
    }

    @Covers("132:AC-3")
    @Test
    void 반려동물을_별로_보내도_다른_반려동물의_처방은_진행_중이다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        prescriptionManager.prescribe(bori, medicine, dailyPrescription(medicine.getId()));
        var nabiPrescription = prescriptionManager.prescribe(nabi, medicine, dailyPrescription(medicine.getId()))
            .prescription();

        petManager.sendToStar(familyId, bori);

        assertThat(prescriptionRepository.findById(nabiPrescription.getId())).get()
            .extracting(Prescription::getProgressStatus)
            .isEqualTo(PrescriptionProgressStatus.ACTIVE);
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

    @Covers({"171:AC-1", "171:AC-5", "R-PET-4"})
    @Test
    void 반려동물을_별로_보내면_그_반려동물의_아직_먹이지_않은_복용만_삭제_상태가_된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var boris = prescriptionManager.prescribe(bori, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        var nabis = prescriptionManager.prescribe(nabi, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        DoseFixture.saveDose(doseRepository, boris, LocalDateTime.now());
        DoseFixture.saveDose(doseRepository, nabis, LocalDateTime.now());

        petManager.sendToStar(familyId, bori);

        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId, Dose::isDeleted)
            .containsExactlyInAnyOrder(tuple(boris, true), tuple(nabis, false));
    }

    @Covers({"171:AC-4", "R-PET-4"})
    @Test
    void 별로_보내기_전에_종료한_처방의_아직_먹이지_않은_복용도_삭제_상태가_된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .ended()
                .create()
        );
        DoseFixture.saveDose(doseRepository, ended.getId(), LocalDateTime.now());

        petManager.sendToStar(familyId, petId);

        assertThat(doseRepository.findAll()).extracting(Dose::isDeleted)
            .containsExactly(true);
    }

    @Covers("161:AC-15")
    @Test
    void 반려동물을_삭제하면_그_반려동물의_처방의_복용만_삭제_상태가_된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var boris = prescriptionManager.prescribe(bori, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        var nabis = prescriptionManager.prescribe(nabi, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        saveDose(boris);
        saveDose(nabis);

        petManager.delete(familyId, bori);

        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId, Dose::isDeleted)
            .containsExactlyInAnyOrder(tuple(boris, true), tuple(nabis, false));
    }

    @Covers({"172:AC-5", "R-PET-5"})
    @ParameterizedTest
    @EnumSource(DoseRecordType.class)
    void 먹임이나_건너뛰기_기록이_있는_반려동물을_삭제하면_거절하고_반려동물과_처방과_복용_시각과_복용과_기록이_남는다(DoseRecordType type) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var prescriptionId = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        saveRecordedDose(prescriptionId, type);

        assertRejected(() -> petManager.delete(familyId, petId), ErrorCode.PET_HAS_RECORDS);

        assertThat(petRepository.findAll()).extracting(Pet::isDeleted)
            .containsExactly(false);
        assertThat(prescriptionRepository.findAll()).extracting(Prescription::isDeleted)
            .containsExactly(false);
        assertThat(prescriptionDoseTimeRepository.findAll()).extracting(PrescriptionDoseTime::isDeleted)
            .containsExactly(false);
        assertThat(doseRepository.findAll()).extracting(Dose::isDeleted)
            .containsExactly(false);
        assertThat(doseRecordRepository.findAll()).extracting(DoseRecord::isDeleted)
            .containsExactly(false);
    }

    @Covers({"172:AC-6", "R-PET-5"})
    @Test
    void 종료한_처방에만_기록이_있는_반려동물을_삭제하면_거절하고_반려동물과_모든_처방이_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var heartMedicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var jointMedicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        prescriptionManager.prescribe(petId, heartMedicine, dailyPrescription(heartMedicine.getId()));
        var ended = prescriptionManager.prescribe(petId, jointMedicine, dailyPrescription(jointMedicine.getId()))
            .prescription()
            .getId();
        saveRecordedDose(ended, DoseRecordType.GIVEN);
        prescriptionManager.end(petId, ended);

        assertRejected(() -> petManager.delete(familyId, petId), ErrorCode.PET_HAS_RECORDS);

        assertThat(petRepository.findAll()).extracting(Pet::isDeleted)
            .containsExactly(false);
        assertThat(prescriptionRepository.findAll()).extracting(Prescription::isDeleted)
            .containsExactly(false, false);
    }

    @Covers("172:AC-7")
    @Test
    void 놓친_복용만_있는_반려동물을_삭제하면_반려동물과_처방과_복용_시각과_복용이_삭제_상태가_된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var prescriptionId = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        DoseFixture.saveDose(doseRepository, prescriptionId, LocalDateTime.now().minusDays(1));

        petManager.delete(familyId, petId);

        assertThat(petRepository.findAll()).extracting(Pet::isDeleted)
            .containsExactly(true);
        assertThat(prescriptionRepository.findAll()).extracting(Prescription::isDeleted)
            .containsExactly(true);
        assertThat(prescriptionDoseTimeRepository.findAll()).extracting(PrescriptionDoseTime::isDeleted)
            .containsExactly(true);
        assertThat(doseRepository.findAll()).extracting(Dose::isDeleted)
            .containsExactly(true);
    }

    @Covers("172:AC-8")
    @Test
    void 기록을_취소해_남은_기록이_없는_반려동물을_삭제하면_반려동물이_삭제_상태가_된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var prescriptionId = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        saveCanceledDose(prescriptionId);

        petManager.delete(familyId, petId);

        assertThat(petRepository.findAll()).extracting(Pet::isDeleted)
            .containsExactly(true);
    }

    @Covers("172:AC-9")
    @Test
    void 같은_가족의_다른_반려동물에게만_기록이_있으면_반려동물을_삭제할_때_그_반려동물만_삭제_상태가_된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        prescriptionManager.prescribe(bori, medicine, dailyPrescription(medicine.getId()));
        var nabis = prescriptionManager.prescribe(nabi, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        saveRecordedDose(nabis, DoseRecordType.GIVEN);

        petManager.delete(familyId, bori);

        assertThat(petRepository.findAll())
            .extracting(Pet::getId, Pet::isDeleted)
            .containsExactlyInAnyOrder(tuple(bori, true), tuple(nabi, false));
    }

    private void saveRecordedDose(Long prescriptionId, DoseRecordType type) {
        var dose = DoseFixture.saveDose(doseRepository, prescriptionId, LocalDateTime.now());
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        doseRecordRepository.saveAndFlush(dose.record(recorderId, type, null, dose.getScheduledAt()));
    }

    private void saveCanceledDose(Long prescriptionId) {
        var dose = DoseFixture.saveDose(doseRepository, prescriptionId, LocalDateTime.now());
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        var record = DoseFixture.saveRecord(doseRecordRepository, dose, recorderId);
        dose.cancelRecord(record, recorderId, dose.getScheduledAt());
        doseRecordRepository.saveAndFlush(record);
    }

    private void saveDose(Long prescriptionId) {
        doseRepository.saveAndFlush(
            Dose.schedule(prescriptionId, LocalDate.now(), new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE))
        );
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
