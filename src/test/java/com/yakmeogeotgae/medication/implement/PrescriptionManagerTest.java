package com.yakmeogeotgae.medication.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.THURSDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.dto.command.NewPrescription;
import com.yakmeogeotgae.medication.dto.command.NewPrescription.NewDoseTime;
import com.yakmeogeotgae.medication.dto.command.UpdatePrescription;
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
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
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
class PrescriptionManagerTest {

    private final PrescriptionManager prescriptionManager;

    private final PrescriptionReader prescriptionReader;

    private final PrescriptionRepository prescriptionRepository;

    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;

    private final DoseRepository doseRepository;

    private final DoseRecordRepository doseRecordRepository;

    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;

    private final FamilyRepository familyRepository;

    private final MemberRepository memberRepository;

    @Test
    void 처방을_걸면_보낸_값이_남고_처방과_약과_이른_시각부터_있는_복용_시각이_돌아온다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var startDate = LocalDate.now().plusDays(1);
        var newPrescription = NewPrescription.of(
            medicine.getId(),
            RepeatType.WEEKDAYS,
            List.of(THURSDAY, MONDAY),
            null,
            null,
            List.of(
                NewDoseTime.of(LocalTime.of(20, 0), new BigDecimal("0.5")),
                NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE)
            ),
            startDate,
            startDate.plusDays(30)
        );

        var prescribed = prescriptionManager.prescribe(petId, medicine, newPrescription);

        var prescriptionId = prescribed.prescription().getId();
        assertThat(prescribed.medicine().getId()).isEqualTo(medicine.getId());
        assertThat(prescribed.doseTimes()).containsExactly(
            new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE),
            new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"))
        );
        assertThat(prescriptionRepository.findAll()).singleElement().satisfies(prescription -> {
            assertThat(prescription.getId()).isEqualTo(prescriptionId);
            assertThat(prescription.getPetId()).isEqualTo(petId);
            assertThat(prescription.getMedicineId()).isEqualTo(medicine.getId());
            assertThat(prescription.getRepeatRule().repeatType()).isEqualTo(RepeatType.WEEKDAYS);
            assertThat(prescription.getRepeatRule().weekdays()).containsExactly(MONDAY, THURSDAY);
            assertThat(prescription.getStartDate()).isEqualTo(startDate);
            assertThat(prescription.getEndDate()).isEqualTo(startDate.plusDays(30));
        });
        assertThat(prescriptionDoseTimeRepository.findAll())
            .extracting(PrescriptionDoseTime::getPrescriptionId, PrescriptionDoseTime::getDoseTime)
            .containsExactlyInAnyOrder(
                tuple(prescriptionId, new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0"))),
                tuple(prescriptionId, new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5")))
            );
    }

    @Covers("125:AC-16")
    @Test
    void 며칠마다로_처방을_걸면_시작일이_기준일이다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var startDate = LocalDate.now().plusDays(3);
        var newPrescription = NewPrescription.of(
            medicine.getId(),
            RepeatType.EVERY_N_DAYS,
            null,
            2,
            null,
            List.of(NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE)),
            startDate,
            null
        );

        prescriptionManager.prescribe(petId, medicine, newPrescription);

        assertThat(prescriptionRepository.findAll()).singleElement()
            .satisfies(
                prescription -> assertThat(prescription.getRepeatRule().intervalStartDate()).isEqualTo(startDate)
            );
    }

    @Covers({"123:AC-10", "R-MED-6"})
    @Test
    void 반려동물에게_같은_약의_진행_중인_처방이_있으면_거절하고_새로_남지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicine.getId());

        assertThatThrownBy(() -> prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId())))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PRESCRIPTION_ALREADY_ACTIVE)
            );
        assertThat(prescriptionRepository.count()).isOne();
    }

    @Test
    void 같은_약의_처방이_다른_반려동물의_것이거나_종료했거나_삭제한_것뿐이면_처방을_건다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        PrescriptionFixture.savePrescription(prescriptionRepository, nabi, medicine.getId());
        prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(medicine.getId())
                .ended()
                .create()
        );
        var deleted = PrescriptionFixture.prescription()
            .petId(petId)
            .medicineId(medicine.getId())
            .create();
        deleted.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(deleted);

        var prescribed = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription();

        assertThat(prescriptionRepository.findById(prescribed.getId())).get()
            .extracting(Prescription::getPetId, Prescription::getProgressStatus, Prescription::isDeleted)
            .containsExactly(petId, PrescriptionProgressStatus.ACTIVE, false);
    }

    @Covers({"125:AC-2", "125:AC-3"})
    @Test
    void 복용_시각을_빼고_더하고_남은_양을_바꾸면_보낸_것만_남고_뺀_시각은_다시_넣을_수_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = savePrescriptionWithDoseTimes(
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId(),
            new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE),
            new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"))
        );

        var updated = prescriptionManager.update(
            petId,
            dailyUpdate(
                prescriptionId,
                NewDoseTime.of(LocalTime.of(20, 0), BigDecimal.ONE),
                NewDoseTime.of(LocalTime.of(9, 0), new BigDecimal("0.5"))
            )
        );

        assertThat(updated.doseTimes()).containsExactly(
            new DoseTime(LocalTime.of(9, 0), new BigDecimal("0.5")),
            new DoseTime(LocalTime.of(20, 0), BigDecimal.ONE)
        );
        assertThat(prescriptionReader.findPrescriptionDoseTimes(List.of(prescriptionId)))
            .extracting(PrescriptionDoseTime::getDoseTime)
            .containsExactly(
                new DoseTime(LocalTime.of(9, 0), new BigDecimal("0.5")),
                new DoseTime(LocalTime.of(20, 0), BigDecimal.ONE)
            );

        prescriptionManager.update(
            petId,
            dailyUpdate(prescriptionId, NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE))
        );

        assertThat(prescriptionReader.findPrescriptionDoseTimes(List.of(prescriptionId)))
            .extracting(PrescriptionDoseTime::getDoseTime)
            .containsExactly(new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE));
    }

    @Covers({"125:AC-4", "125:AC-6", "R-MED-21"})
    @Test
    void 며칠마다의_처방을_수정하면_다음에_먹일_날이_기준일로_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var startDate = LocalDate.now().minusDays(3);
        var prescriptionId = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .repeatRule(new RepeatRule(RepeatType.EVERY_N_DAYS, null, 2, startDate, null))
                .startDate(startDate)
                .create()
        ).getId();
        var nextDoseDate = LocalDate.now().plusDays(1);
        var everyTwoDays = update(prescriptionId, RepeatType.EVERY_N_DAYS, 2, nextDoseDate);

        prescriptionManager.update(petId, everyTwoDays);

        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .satisfies(prescription -> {
                assertThat(prescription.getRepeatRule().intervalDays()).isEqualTo(2);
                assertThat(prescription.getRepeatRule().intervalStartDate()).isEqualTo(nextDoseDate);
            });
    }

    @Covers("125:AC-17")
    @Test
    void 종료한_처방을_수정하면_리소스를_찾을_수_없다고_거절하고_처방은_그대로다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();
        prescriptionManager.end(petId, prescriptionId);
        var update = update(prescriptionId, RepeatType.EVERY_N_DAYS, 2, LocalDate.now().plusDays(1));

        assertThatThrownBy(() -> prescriptionManager.update(petId, update))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .satisfies(
                prescription -> assertThat(prescription.getRepeatRule().repeatType()).isEqualTo(RepeatType.DAILY)
            );
    }

    @Test
    void 처방을_삭제하면_그_처방과_복용_시각과_복용만_삭제_상태가_되고_기록이_있는_다른_처방의_것은_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var heartMedicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var jointMedicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var heart = prescriptionManager.prescribe(petId, heartMedicine, dailyPrescription(heartMedicine.getId()))
            .prescription()
            .getId();
        var joint = prescriptionManager.prescribe(petId, jointMedicine, dailyPrescription(jointMedicine.getId()))
            .prescription()
            .getId();
        DoseFixture.saveDose(doseRepository, heart, LocalDateTime.now().minusDays(1));
        saveGivenDose(joint);

        prescriptionManager.delete(petId, heart);

        assertThat(prescriptionRepository.findAll())
            .extracting(Prescription::getId, Prescription::isDeleted)
            .containsExactlyInAnyOrder(tuple(heart, true), tuple(joint, false));
        assertThat(prescriptionDoseTimeRepository.findAll())
            .extracting(PrescriptionDoseTime::getPrescriptionId, PrescriptionDoseTime::isDeleted)
            .containsExactlyInAnyOrder(tuple(heart, true), tuple(joint, false));
        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId, Dose::isDeleted)
            .containsExactlyInAnyOrder(tuple(heart, true), tuple(joint, false));
    }

    @Test
    void 처방을_종료하면_종료_상태와_종료한_시각과_복용_시각이_남고_뒤에_먹이기로_한_복용만_삭제된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var prescriptionId = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        var before = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        var earlier = DoseFixture.saveDose(doseRepository, prescriptionId, before.minusMinutes(1)).getId();
        var later = DoseFixture.saveDose(doseRepository, prescriptionId, before.plusHours(1)).getId();

        prescriptionManager.end(petId, prescriptionId);

        assertThat(prescriptionRepository.findAll()).singleElement().satisfies(prescription -> {
            assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ENDED);
            assertThat(prescription.getEndedAt()).isBetween(before, LocalDateTime.now());
            assertThat(prescription.isDeleted()).isFalse();
        });
        assertThat(prescriptionDoseTimeRepository.findAll())
            .extracting(PrescriptionDoseTime::getDoseTime, PrescriptionDoseTime::isDeleted)
            .containsExactly(tuple(new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0")), false));
        assertThat(doseRepository.findAll())
            .extracting(Dose::getId, Dose::isDeleted)
            .containsExactlyInAnyOrder(tuple(earlier, false), tuple(later, true));
    }

    @Covers("126:AC-3")
    @Test
    void 이미_종료한_처방을_다시_종료하면_리소스를_찾을_수_없다고_거절하고_종료한_시각이_그대로다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .ended()
                .create()
        );

        assertThatThrownBy(() -> prescriptionManager.end(petId, ended.getId()))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
        assertThat(prescriptionRepository.findAll()).singleElement()
            .extracting(Prescription::getEndedAt)
            .isEqualTo(ended.getEndedAt());
    }

    @Test
    void 종료한_처방을_다시_활성화하면_진행_중인_처방으로_남고_복용_시각은_그대로이며_오늘_복용은_생기지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .startDate(LocalDate.now().minusDays(3))
                .ended()
                .create()
        ).getId();
        var lastMinute = new DoseTime(LocalTime.of(23, 59), new BigDecimal("1.0"));
        prescriptionDoseTimeRepository.saveAndFlush(PrescriptionDoseTime.create(prescriptionId, lastMinute));
        var before = LocalDate.now();

        prescriptionManager.reactivate(petId, prescriptionId);

        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .satisfies(prescription -> {
                assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ACTIVE);
                assertThat(prescription.getEndedAt()).isNull();
                assertThat(prescription.getStartDate()).isBetween(before.plusDays(1), LocalDate.now().plusDays(1));
            });
        assertThat(prescriptionReader.findPrescriptionDoseTimes(List.of(prescriptionId)))
            .extracting(PrescriptionDoseTime::getDoseTime)
            .containsExactly(lastMinute);
        assertThat(doseRepository.findAll()).isEmpty();
    }

    @Covers("127:AC-5")
    @Test
    void 진행_중인_처방을_다시_활성화하면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();

        assertRejected(() -> prescriptionManager.reactivate(petId, prescriptionId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"127:AC-6", "R-MED-6"})
    @Test
    void 같은_약의_진행_중인_처방이_있으면_다시_활성화를_거절하고_종료한_처방은_그대로다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(medicineId)
                .ended()
                .create()
        );
        PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId);

        assertRejected(
            () -> prescriptionManager.reactivate(petId, ended.getId()),
            ErrorCode.PRESCRIPTION_ALREADY_ACTIVE
        );
        assertThat(prescriptionRepository.findById(ended.getId())).get()
            .satisfies(prescription -> {
                assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ENDED);
                assertThat(prescription.getEndedAt()).isEqualTo(ended.getEndedAt());
            });
    }

    @Covers({"162:AC-1", "R-MED-7"})
    @Test
    void 처방을_걸면_건_시각_뒤의_오늘_복용이_생긴다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var today = LocalDate.now();
        var newPrescription = NewPrescription.of(
            medicine.getId(),
            RepeatType.DAILY,
            null,
            null,
            null,
            List.of(
                NewDoseTime.of(LocalTime.of(0, 0, 1), BigDecimal.ONE),
                NewDoseTime.of(LocalTime.of(23, 59, 59), BigDecimal.ONE)
            ),
            today,
            null
        );

        var prescribed = prescriptionManager.prescribe(petId, medicine, newPrescription).prescription();

        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId, Dose::getScheduledAt)
            .containsExactly(tuple(prescribed.getId(), today.atTime(23, 59, 59)));
    }

    @Test
    void 기록이_있는_처방을_삭제하면_거절하고_처방과_복용_시각과_복용과_기록이_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var prescriptionId = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        saveGivenDose(prescriptionId);

        assertRejected(
            () -> prescriptionManager.delete(petId, prescriptionId),
            ErrorCode.PRESCRIPTION_HAS_RECORDS
        );

        assertThat(prescriptionRepository.findAll()).extracting(Prescription::isDeleted)
            .containsExactly(false);
        assertThat(prescriptionDoseTimeRepository.findAll()).extracting(PrescriptionDoseTime::isDeleted)
            .containsExactly(false);
        assertThat(doseRepository.findAll()).extracting(Dose::isDeleted)
            .containsExactly(false);
        assertThat(doseRecordRepository.findAll()).extracting(DoseRecord::isDeleted)
            .containsExactly(false);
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

    private UpdatePrescription update(
        Long prescriptionId,
        RepeatType repeatType,
        Integer intervalDays,
        LocalDate nextDoseDate
    ) {
        return UpdatePrescription.of(
            prescriptionId,
            repeatType,
            null,
            intervalDays,
            null,
            nextDoseDate,
            List.of(NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE)),
            null
        );
    }

    private UpdatePrescription dailyUpdate(Long prescriptionId, NewDoseTime... doseTimes) {
        return UpdatePrescription.of(
            prescriptionId,
            RepeatType.DAILY,
            null,
            null,
            null,
            null,
            List.of(doseTimes),
            null
        );
    }

    private Long savePrescriptionWithDoseTimes(Long petId, Long medicineId, DoseTime... doseTimes) {
        Long prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        PrescriptionFixture.saveDoseTimes(prescriptionDoseTimeRepository, prescriptionId, doseTimes);

        return prescriptionId;
    }

}
