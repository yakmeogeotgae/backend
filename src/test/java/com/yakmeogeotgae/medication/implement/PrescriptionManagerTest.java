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
import com.yakmeogeotgae.medication.domain.DoseRecordType;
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
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.implement.PetManager;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.entity.EntityStatus;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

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
    private final PetManager petManager;
    private final PetRepository petRepository;

    private final FamilyRepository familyRepository;

    private final MemberRepository memberRepository;

    @Covers("123:AC-1")
    @Test
    void 처방을_걸면_반려동물과_약과_요일과_복용_시각과_시작일과_끝나는_날이_남는다() {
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

        var prescribed = prescriptionManager.prescribe(petId, medicine, newPrescription).prescription();

        assertThat(prescriptionRepository.findAll()).singleElement().satisfies(prescription -> {
            assertThat(prescription.getId()).isEqualTo(prescribed.getId());
            assertThat(prescription.getPetId()).isEqualTo(petId);
            assertThat(prescription.getMedicineId()).isEqualTo(medicine.getId());
            assertThat(prescription.getRepeatRule().repeatType()).isEqualTo(RepeatType.WEEKDAYS);
            assertThat(prescription.getRepeatRule().weekdays()).containsExactly(MONDAY, THURSDAY);
            assertThat(prescription.getStartDate()).isEqualTo(startDate);
            assertThat(prescription.getEndDate()).isEqualTo(startDate.plusDays(30));
        });
        assertThat(prescriptionDoseTimeRepository.findAll())
            .allSatisfy(doseTime -> assertThat(doseTime.getPrescriptionId()).isEqualTo(prescribed.getId()))
            .extracting(PrescriptionDoseTime::getDoseTime)
            .containsExactlyInAnyOrder(
                new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0")),
                new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"))
            );
    }

    @Covers("123:AC-4")
    @Test
    void 처방을_걸면_처방과_약과_이른_시각부터_있는_복용_시각이_돌아온다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var eveningFirst = NewPrescription.of(
            medicine.getId(),
            RepeatType.DAILY,
            null,
            null,
            null,
            List.of(
                NewDoseTime.of(LocalTime.of(20, 0), new BigDecimal("0.5")),
                NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE)
            ),
            LocalDate.now().plusDays(1),
            null
        );

        var prescribed = prescriptionManager.prescribe(petId, medicine, eveningFirst);

        assertThat(prescribed.prescription().getPetId()).isEqualTo(petId);
        assertThat(prescribed.medicine().getId()).isEqualTo(medicine.getId());
        assertThat(prescribed.doseTimes()).containsExactly(
            new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE),
            new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"))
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

    @Covers({"123:AC-11", "R-MED-6"})
    @Test
    void 같은_약을_다른_반려동물에게_걸면_처방이_따로_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        PrescriptionFixture.savePrescription(prescriptionRepository, bori, medicine.getId());

        prescriptionManager.prescribe(nabi, medicine, dailyPrescription(medicine.getId()));

        assertThat(prescriptionRepository.findAll()).extracting(Prescription::getPetId)
            .containsExactlyInAnyOrder(bori, nabi);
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

    @Covers("125:AC-7")
    @Test
    void 요일_지정으로_수정하면_요일이_남고_다시_매일로_수정하면_방식의_값이_남지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();
        var weekly = UpdatePrescription.of(
            prescriptionId,
            RepeatType.WEEKDAYS,
            List.of(THURSDAY, MONDAY),
            null,
            null,
            null,
            List.of(NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE)),
            null
        );

        prescriptionManager.update(petId, weekly);

        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .satisfies(
                prescription -> assertThat(prescription.getRepeatRule().weekdays()).containsExactly(MONDAY, THURSDAY)
            );

        prescriptionManager.update(
            petId,
            dailyUpdate(prescriptionId, NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE))
        );

        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .satisfies(prescription -> {
                assertThat(prescription.getRepeatRule().repeatType()).isEqualTo(RepeatType.DAILY);
                assertThat(prescription.getRepeatRule().weekdays()).isNull();
            });
    }

    @Covers("125:AC-7")
    @Test
    void 매달_같은_날로_수정하면_그_방식의_값만_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();
        prescriptionManager.update(
            petId,
            update(prescriptionId, RepeatType.EVERY_N_DAYS, 2, LocalDate.now().plusDays(1))
        );
        var monthly = UpdatePrescription.of(
            prescriptionId,
            RepeatType.MONTHLY,
            null,
            null,
            15,
            null,
            List.of(NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE)),
            null
        );

        prescriptionManager.update(petId, monthly);

        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .satisfies(prescription -> {
                assertThat(prescription.getRepeatRule().repeatType()).isEqualTo(RepeatType.MONTHLY);
                assertThat(prescription.getRepeatRule().dayOfMonth()).isEqualTo(15);
                assertThat(prescription.getRepeatRule().intervalDays()).isNull();
                assertThat(prescription.getRepeatRule().intervalStartDate()).isNull();
            });
    }

    @Covers("125:AC-11")
    @Test
    void 끝나는_날_없이_수정하면_남아_있던_끝나는_날이_없어진다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .endDate(LocalDate.now().plusDays(10))
                .create()
        ).getId();

        prescriptionManager.update(
            petId,
            dailyUpdate(prescriptionId, NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE))
        );

        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .satisfies(prescription -> assertThat(prescription.getEndDate()).isNull());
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

    @Covers("125:AC-9")
    @Test
    void 수정이_거절되면_처방과_복용_시각이_바뀌지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var morning = new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0"));
        var prescriptionId = savePrescriptionWithDoseTimes(
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId(),
            morning
        );
        var endedYesterday = UpdatePrescription.of(
            prescriptionId,
            RepeatType.MONTHLY,
            null,
            null,
            15,
            null,
            List.of(NewDoseTime.of(LocalTime.of(20, 0), BigDecimal.ONE)),
            LocalDate.now().minusDays(1)
        );

        assertThatThrownBy(() -> prescriptionManager.update(petId, endedYesterday))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED)
            );
        assertThat(prescriptionRepository.findById(prescriptionId)).get()
            .satisfies(
                prescription -> assertThat(prescription.getRepeatRule().repeatType()).isEqualTo(RepeatType.DAILY)
            );
        assertThat(prescriptionReader.findPrescriptionDoseTimes(List.of(prescriptionId)))
            .extracting(PrescriptionDoseTime::getDoseTime)
            .containsExactly(morning);
    }

    @Covers("128:AC-1")
    @Test
    void 처방을_삭제하면_처방과_그_처방의_복용_시각이_삭제_상태가_된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var twiceADay = NewPrescription.of(
            medicine.getId(),
            RepeatType.DAILY,
            null,
            null,
            null,
            List.of(
                NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE),
                NewDoseTime.of(LocalTime.of(20, 0), BigDecimal.ONE)
            ),
            LocalDate.now().plusDays(1),
            null
        );
        var boris = prescriptionManager.prescribe(bori, medicine, twiceADay).prescription().getId();
        var nabis = prescriptionManager
            .prescribe(
                PetFixture.savePet(petRepository, familyId, "나비").getId(),
                medicine,
                dailyPrescription(medicine.getId())
            )
            .prescription()
            .getId();

        prescriptionManager.delete(bori, boris);

        assertThat(prescriptionRepository.findAll())
            .extracting(Prescription::getId, Prescription::isDeleted)
            .containsExactlyInAnyOrder(tuple(boris, true), tuple(nabis, false));
        assertThat(prescriptionDoseTimeRepository.findAll())
            .extracting(PrescriptionDoseTime::getPrescriptionId, PrescriptionDoseTime::isDeleted)
            .containsExactlyInAnyOrder(tuple(boris, true), tuple(boris, true), tuple(nabis, false));
    }

    @Covers("128:AC-2")
    @Test
    void 삭제한_처방과_같은_약을_같은_반려동물에게_다시_걸면_처방이_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var deleted = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription();
        prescriptionManager.delete(petId, deleted.getId());

        var prescribed = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription();

        assertThat(prescriptionRepository.findById(prescribed.getId()))
            .hasValueSatisfying(prescription -> assertThat(prescription.isActive()).isTrue());
    }

    @Covers("128:AC-5")
    @Test
    void 다른_반려동물의_처방을_삭제하면_리소스를_찾을_수_없다고_거절하고_처방이_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabis = prescriptionManager
            .prescribe(
                PetFixture.savePet(petRepository, familyId, "나비").getId(),
                medicine,
                dailyPrescription(medicine.getId())
            )
            .prescription()
            .getId();

        assertThatThrownBy(() -> prescriptionManager.delete(bori, nabis))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
        assertThat(prescriptionRepository.findById(nabis))
            .hasValueSatisfying(prescription -> assertThat(prescription.isActive()).isTrue());
    }

    @Covers("126:AC-1")
    @Test
    void 처방을_종료하면_종료_상태와_종료한_시각이_남고_처방은_삭제되지_않으며_복용_시각은_그대로다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var prescriptionId = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        var before = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        prescriptionManager.end(petId, prescriptionId);

        assertThat(prescriptionRepository.findAll()).singleElement().satisfies(prescription -> {
            assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ENDED);
            assertThat(prescription.getEndedAt()).isBetween(before, LocalDateTime.now());
            assertThat(prescription.isDeleted()).isFalse();
        });
        assertThat(prescriptionDoseTimeRepository.findAll())
            .extracting(PrescriptionDoseTime::getDoseTime)
            .containsExactly(new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0")));
    }

    @Covers("170:AC-1")
    @Test
    void 처방을_종료하면_뒤에_먹이기로_한_기록_없는_복용이_삭제된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        var now = LocalDateTime.now()
            .truncatedTo(ChronoUnit.MINUTES);
        var earlier = DoseFixture.saveDose(doseRepository, prescriptionId, now.minusMinutes(1));
        DoseFixture.saveDose(doseRepository, prescriptionId, now.plusHours(1));

        prescriptionManager.end(petId, prescriptionId);

        assertThat(doseRepository.findAllByPrescriptionIdInAndStatus(List.of(prescriptionId), EntityStatus.ACTIVE))
            .extracting(Dose::getId)
            .containsExactly(earlier.getId());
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

    @Covers({"126:AC-2", "R-MED-6"})
    @Test
    void 종료한_처방의_약을_같은_반려동물에게_다시_걸면_진행_중인_처방이_새로_남는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(medicine.getId())
                .ended()
                .create()
        );

        var prescribed = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription();

        assertThat(prescriptionRepository.findAll())
            .extracting(Prescription::getId, Prescription::getProgressStatus)
            .containsExactlyInAnyOrder(
                tuple(ended.getId(), PrescriptionProgressStatus.ENDED),
                tuple(prescribed.getId(), PrescriptionProgressStatus.ACTIVE)
            );
    }

    @Covers("176:AC-1")
    @Test
    void 종료한_처방을_다시_활성화하면_진행_중인_처방으로_남고_복용_시각은_그대로다() {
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
        var morning = new DoseTime(LocalTime.of(8, 0), new BigDecimal("1.0"));
        prescriptionDoseTimeRepository.saveAndFlush(PrescriptionDoseTime.create(prescriptionId, morning));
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
            .containsExactly(morning);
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

        prescriptionManager.endAllPastEndDate();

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

        prescriptionManager.endAllPastEndDate();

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

        prescriptionManager.endAllPastEndDate();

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

        prescriptionManager.endAllPastEndDate();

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
    void 처방을_삭제하면_그_처방의_복용만_삭제_상태가_된다() {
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

        prescriptionManager.delete(bori, boris);

        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId, Dose::isDeleted)
            .containsExactlyInAnyOrder(tuple(boris, true), tuple(nabis, false));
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

    @Covers({"176:AC-5", "R-MED-7"})
    @Test
    void 종료한_처방을_다시_활성화하면_뒤의_복용_시각이_있어도_오늘_복용이_생기지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var today = LocalDate.now();
        var prescriptionId = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .startDate(today.minusDays(3))
                .ended()
                .create()
        ).getId();
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.of(23, 59, 59), BigDecimal.ONE)
        );

        prescriptionManager.reactivate(petId, prescriptionId);

        assertThat(doseRepository.findAll()).isEmpty();
    }

    @Covers({"172:AC-1", "R-MED-10"})
    @ParameterizedTest
    @EnumSource(DoseRecordType.class)
    void 먹임이나_건너뛰기_기록이_있는_처방을_삭제하면_거절하고_처방과_복용_시각과_복용과_기록이_남는다(DoseRecordType type) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var prescriptionId = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        saveRecordedDose(prescriptionId, type);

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

    @Covers("172:AC-2")
    @Test
    void 놓친_복용만_있는_처방을_삭제하면_처방과_복용_시각과_복용이_삭제_상태가_된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var prescriptionId = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        DoseFixture.saveDose(doseRepository, prescriptionId, LocalDateTime.now().minusDays(1));

        prescriptionManager.delete(petId, prescriptionId);

        assertThat(prescriptionRepository.findAll()).extracting(Prescription::isDeleted)
            .containsExactly(true);
        assertThat(prescriptionDoseTimeRepository.findAll()).extracting(PrescriptionDoseTime::isDeleted)
            .containsExactly(true);
        assertThat(doseRepository.findAll()).extracting(Dose::isDeleted)
            .containsExactly(true);
    }

    @Covers("172:AC-3")
    @Test
    void 기록을_취소해_남은_기록이_없는_처방을_삭제하면_처방이_삭제_상태가_된다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var prescriptionId = prescriptionManager.prescribe(petId, medicine, dailyPrescription(medicine.getId()))
            .prescription()
            .getId();
        saveCanceledDose(prescriptionId);

        prescriptionManager.delete(petId, prescriptionId);

        assertThat(prescriptionRepository.findAll()).extracting(Prescription::isDeleted)
            .containsExactly(true);
    }

    @Covers("172:AC-4")
    @Test
    void 같은_반려동물의_다른_처방에만_기록이_있으면_처방을_삭제할_때_그_처방만_삭제_상태가_된다() {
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
        saveRecordedDose(joint, DoseRecordType.GIVEN);

        prescriptionManager.delete(petId, heart);

        assertThat(prescriptionRepository.findAll())
            .extracting(Prescription::getId, Prescription::isDeleted)
            .containsExactlyInAnyOrder(tuple(heart, true), tuple(joint, false));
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
