package com.yakmeogeotgae.medication.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseGiven;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.dto.command.NewDoseRecord;
import com.yakmeogeotgae.medication.dto.command.NewPrescription;
import com.yakmeogeotgae.medication.dto.command.NewPrescription.NewDoseTime;
import com.yakmeogeotgae.medication.dto.command.UpdatePrescription;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary.Recorder;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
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
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@IntegrationTest
@RecordApplicationEvents
@RequiredArgsConstructor
class DoseManagerTest {

    private final DoseManager doseManager;
    private final PrescriptionManager prescriptionManager;

    private final DoseRepository doseRepository;
    private final DoseRecordRepository doseRecordRepository;

    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;

    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;

    private final FamilyRepository familyRepository;

    private final MemberRepository memberRepository;

    private final JdbcTemplate jdbcTemplate;

    @Test
    void 오늘이_먹이는_날인_진행_중인_처방만_삭제하지_않은_복용_시각마다_오늘의_그_시각과_양의_복용이_생긴다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = savePrescriptionOf(familyId, petId, PrescriptionFixture.prescription());
        var morning = new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE);
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.MIDNIGHT, BigDecimal.ONE),
            new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"))
        );
        var removed = PrescriptionDoseTime.create(prescriptionId, morning);
        removed.delete(LocalDateTime.now());
        prescriptionDoseTimeRepository.saveAndFlush(removed);
        var today = LocalDate.now();
        var ended = savePrescriptionOf(familyId, petId, PrescriptionFixture.prescription().ended());
        var startsTomorrow = savePrescriptionOf(
            familyId,
            petId,
            PrescriptionFixture.prescription()
                .startDate(today.plusDays(1))
        );
        var deletedId = savePrescriptionOf(familyId, petId, PrescriptionFixture.prescription());
        var deleted = prescriptionRepository.findById(deletedId).orElseThrow();
        deleted.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(deleted);
        var deletedFamily = FamilyFixture.saveFamily(memberRepository, familyRepository);
        var petOfDeletedFamily = PetFixture.savePet(petRepository, deletedFamily.getId(), "나비").getId();
        var ofDeletedFamily = savePrescriptionOf(
            deletedFamily.getId(),
            petOfDeletedFamily,
            PrescriptionFixture.prescription()
        );
        deletedFamily.delete(LocalDateTime.now());
        familyRepository.saveAndFlush(deletedFamily);
        for (Long excluded : List.of(ended, startsTomorrow, deletedId, ofDeletedFamily)) {
            PrescriptionFixture.saveDoseTimes(prescriptionDoseTimeRepository, excluded, morning);
        }
        for (Long id : List.of(prescriptionId, ended, startsTomorrow, deletedId, ofDeletedFamily)) {
            PrescriptionFixture.changeDoseTimesCreatedAt(jdbcTemplate, id, LocalDateTime.now().minusDays(1));
        }

        doseManager.scheduleToday();

        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId, Dose::getScheduledAt, Dose::getAmount)
            .containsExactlyInAnyOrder(
                tuple(prescriptionId, today.atStartOfDay(), new BigDecimal("1.0")),
                tuple(prescriptionId, today.atTime(20, 0), new BigDecimal("0.5"))
            );
    }

    @Test
    void 오늘의_복용이_이미_있으면_다시_실행해도_복용이_늘지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.MIDNIGHT, BigDecimal.ONE)
        );
        PrescriptionFixture.changeDoseTimesCreatedAt(jdbcTemplate, prescriptionId, LocalDateTime.now().minusDays(1));
        doseManager.scheduleToday();

        doseManager.scheduleToday();

        assertThat(doseRepository.count()).isOne();
    }

    @Test
    void 오늘_건_처방에는_건_시각보다_앞인_복용_시각의_복용이_생기지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicine = MedicineFixture.saveMedicine(medicineRepository, familyId);
        var newPrescription = NewPrescription.of(
            medicine.getId(),
            RepeatType.DAILY,
            null,
            null,
            null,
            List.of(NewDoseTime.of(LocalTime.MIDNIGHT, BigDecimal.ONE)),
            LocalDate.now(),
            null
        );
        prescriptionManager.prescribe(petId, medicine, newPrescription);

        doseManager.scheduleToday();

        assertThat(doseRepository.findAll()).isEmpty();
    }

    @Test
    void 어제와_오늘의_복용이_없으면_지난_시각을_포함한_오늘의_복용만_생긴다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var today = LocalDate.now();
        var prescriptionId = savePrescriptionOf(
            familyId,
            petId,
            PrescriptionFixture.prescription()
                .startDate(today.minusDays(2))
        );
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.MIDNIGHT, BigDecimal.ONE),
            new DoseTime(LocalTime.of(23, 59), BigDecimal.ONE)
        );
        PrescriptionFixture.changeDoseTimesCreatedAt(jdbcTemplate, prescriptionId, LocalDateTime.now().minusDays(2));

        doseManager.scheduleToday();

        assertThat(doseRepository.findAll())
            .extracting(Dose::getScheduledAt)
            .containsExactlyInAnyOrder(today.atStartOfDay(), today.atTime(23, 59));
    }

    @Test
    void 오늘_0시_0분_10초부터_생긴_복용_시각의_복용은_생기지_않고_그_전에_생긴_것은_생긴다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var before = savePrescriptionOf(familyId, petId, PrescriptionFixture.prescription());
        var after = savePrescriptionOf(familyId, petId, PrescriptionFixture.prescription());
        var morning = new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE);
        PrescriptionFixture.saveDoseTimes(prescriptionDoseTimeRepository, before, morning);
        PrescriptionFixture.saveDoseTimes(prescriptionDoseTimeRepository, after, morning);
        var today = LocalDate.now();
        PrescriptionFixture.changeDoseTimesCreatedAt(jdbcTemplate, before, today.atTime(0, 0, 9));
        PrescriptionFixture.changeDoseTimesCreatedAt(jdbcTemplate, after, today.atTime(0, 0, 10));

        doseManager.scheduleToday();

        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId)
            .containsExactly(before);
    }

    @Test
    void 오늘_복용_시각을_수정한_처방은_새_시각의_오늘_복용이_생기지_않고_옛_시각의_복용은_그대로다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var today = LocalDate.now();
        var prescriptionId = savePrescriptionOf(
            familyId,
            petId,
            PrescriptionFixture.prescription()
                .startDate(today.minusDays(1))
        );
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE)
        );
        PrescriptionFixture.changeDoseTimesCreatedAt(jdbcTemplate, prescriptionId, LocalDateTime.now().minusDays(1));
        DoseFixture.saveDose(doseRepository, prescriptionId, today.atTime(8, 0));
        var updatePrescription = UpdatePrescription.of(
            prescriptionId,
            RepeatType.DAILY,
            null,
            null,
            null,
            null,
            List.of(NewDoseTime.of(LocalTime.of(9, 0), BigDecimal.ONE)),
            null
        );
        prescriptionManager.update(petId, updatePrescription);

        doseManager.scheduleToday();

        assertThat(doseRepository.findAll())
            .extracting(Dose::getScheduledAt, Dose::isDeleted)
            .containsExactly(tuple(today.atTime(8, 0), false));
    }

    @Covers({"162:AC-1", "R-MED-7"})
    @Test
    void 처방의_오늘_복용은_그_시각_뒤의_복용_시각만_그_시각의_양으로_생긴다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescription = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId);
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescription.getId(),
            new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE),
            new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"))
        );
        var today = LocalDate.now();

        doseManager.scheduleRestOfToday(prescription, today.atTime(12, 0));

        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId, Dose::getScheduledAt, Dose::getAmount)
            .containsExactly(tuple(prescription.getId(), today.atTime(20, 0), new BigDecimal("0.5")));
    }

    @Test
    void 기록이_없는_복용을_사유와_함께_건너뛰면_누른_사람과_종류와_사유와_누른_시각의_기록이_저장된다() {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));
        var familyId = savedFamilyId();
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        var now = LocalDateTime.of(2026, 12, 14, 7, 55);
        var reason = "병원에서 저녁 약은 먹이지 말라고 함";

        doseManager
            .record(familyId, dose.getId(), recorderId, NewDoseRecord.of(DoseRecordType.SKIPPED, reason), now);

        assertThat(doseRecordRepository.findAll())
            .extracting(
                DoseRecord::getDoseId,
                DoseRecord::getRecorderId,
                DoseRecord::getType,
                DoseRecord::getReason,
                DoseRecord::getRecordedAt
            )
            .containsExactly(tuple(dose.getId(), recorderId, DoseRecordType.SKIPPED, reason, now));
    }

    @Test
    void 다른_구성원이_건너뛴_복용에_먹임을_기록하면_먼저_한_건너뛰기를_사유와_함께_알려_주며_거절하고_먹였다고_알리지_않는다(
        ApplicationEvents events
    ) {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 20, 0));
        var familyId = savedFamilyId();
        var sister = memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname("누나")
                .profileIcon(ProfileIcon.ICON_2)
                .create()
        );
        var first = DoseFixture.saveSkip(doseRecordRepository, dose, sister.getId(), "병원에서 저녁 약은 먹이지 말라고 함");
        var fatherId = MemberFixture.saveMember(memberRepository).getId();

        assertThatThrownBy(
            () -> doseManager.record(
                familyId,
                dose.getId(),
                fatherId,
                NewDoseRecord.of(DoseRecordType.GIVEN, null),
                LocalDateTime.of(2026, 12, 14, 20, 5)
            )
        )
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DOSE_ALREADY_RECORDED);
                assertThat(e.getData()).isEqualTo(
                    new DoseRecordSummary(
                        DoseRecordType.SKIPPED,
                        new Recorder(sister.getId(), "누나", ProfileIcon.ICON_2),
                        LocalDateTime.of(2026, 12, 14, 20, 0),
                        "병원에서 저녁 약은 먹이지 말라고 함"
                    )
                );
            });
        assertThat(doseRecordRepository.findAll()).extracting(DoseRecord::getId)
            .containsExactly(first.getId());
        assertThat(events.stream(DoseGiven.class)).isEmpty();
    }

    @Test
    void 먼저_기록한_회원이_탈퇴한_복용에_기록하면_먼저_한_기록을_탈퇴한_회원으로_알려_주며_거절한다() {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));
        var familyId = savedFamilyId();
        var withdrawn = MemberFixture.saveMember(memberRepository);
        DoseFixture.saveRecord(doseRecordRepository, dose, withdrawn.getId());
        withdrawn.withdraw(LocalDateTime.of(2026, 12, 14, 8, 1));
        memberRepository.saveAndFlush(withdrawn);
        var fatherId = MemberFixture.saveMember(memberRepository).getId();

        assertThatThrownBy(
            () -> doseManager.record(
                familyId,
                dose.getId(),
                fatherId,
                NewDoseRecord.of(DoseRecordType.GIVEN, null),
                LocalDateTime.of(2026, 12, 14, 8, 5)
            )
        )
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DOSE_ALREADY_RECORDED);
                assertThat(e.getData()).isEqualTo(
                    new DoseRecordSummary(
                        DoseRecordType.GIVEN,
                        new Recorder(null, "탈퇴한 회원", null),
                        LocalDateTime.of(2026, 12, 14, 8, 0),
                        null
                    )
                );
            });
    }

    @Test
    void 놓친_복용에_먹임을_기록해도_먹였다고_한_번_알린다(ApplicationEvents events) {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));
        var familyId = savedFamilyId();
        var recorderId = MemberFixture.saveMember(memberRepository).getId();

        doseManager.record(
            familyId,
            dose.getId(),
            recorderId,
            NewDoseRecord.of(DoseRecordType.GIVEN, null),
            LocalDateTime.of(2026, 12, 14, 10, 0)
        );

        assertThat(events.stream(DoseGiven.class)).containsExactly(new DoseGiven(dose.getId(), recorderId));
    }

    @Covers("194:AC-6")
    @Test
    void 건너뛰기를_기록하면_먹였다고_알리지_않는다(ApplicationEvents events) {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));
        var familyId = savedFamilyId();
        var recorderId = MemberFixture.saveMember(memberRepository).getId();

        doseManager.record(
            familyId,
            dose.getId(),
            recorderId,
            NewDoseRecord.of(DoseRecordType.SKIPPED, null),
            LocalDateTime.of(2026, 12, 14, 8, 0)
        );

        assertThat(events.stream(DoseGiven.class)).isEmpty();
    }

    @Test
    void 기록을_취소하면_기록이_없어지고_다른_구성원이_다시_기록할_수_있다() {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));
        var familyId = savedFamilyId();
        var fatherId = MemberFixture.saveMember(memberRepository).getId();
        var sisterId = MemberFixture.saveMember(memberRepository).getId();
        DoseFixture.saveRecord(doseRecordRepository, dose, fatherId);

        doseManager.cancelRecord(familyId, dose.getId(), fatherId, LocalDateTime.of(2026, 12, 14, 8, 5));
        doseManager.record(
            familyId,
            dose.getId(),
            sisterId,
            NewDoseRecord.of(DoseRecordType.GIVEN, null),
            LocalDateTime.of(2026, 12, 14, 8, 10)
        );

        assertThat(doseRecordRepository.findAll())
            .extracting(DoseRecord::getRecorderId, DoseRecord::isDeleted)
            .containsExactlyInAnyOrder(tuple(fatherId, true), tuple(sisterId, false));
    }

    @Covers("162:AC-3")
    @Test
    void 시작일이_내일인_처방은_오늘의_남은_복용이_생기지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescription = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .startDate(LocalDate.now().plusDays(1))
                .create()
        );
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescription.getId(),
            new DoseTime(LocalTime.of(20, 0), BigDecimal.ONE)
        );

        doseManager.scheduleRestOfToday(prescription, LocalDate.now().atStartOfDay());

        assertThat(doseRepository.findAll()).isEmpty();
    }

    @Test
    void 처방의_남은_복용을_삭제하면_그_처방의_기록이_없거나_취소한_복용_가운데_받은_시각보다_뒤의_것만_삭제된다() {
        var endedAt = LocalDateTime.of(2026, 12, 14, 12, 0);
        var earlier = saveDose(endedAt.minusMinutes(1));
        var prescriptionId = earlier.getPrescriptionId();
        var atEnd = DoseFixture.saveDose(doseRepository, prescriptionId, endedAt);
        var later = DoseFixture.saveDose(doseRepository, prescriptionId, endedAt.plusMinutes(1));
        var recorded = DoseFixture.saveDose(doseRepository, prescriptionId, endedAt.plusMinutes(30));
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        DoseFixture.saveRecord(doseRecordRepository, recorded, recorderId);
        var canceled = DoseFixture.saveDose(doseRepository, prescriptionId, endedAt.plusMinutes(40));
        saveCanceledRecord(canceled, recorderId);
        var others = saveDose(endedAt.plusMinutes(1));

        doseManager.deleteRemaining(prescriptionId, endedAt);

        assertThat(doseRepository.findAll())
            .extracting(Dose::getId, Dose::isDeleted)
            .containsExactlyInAnyOrder(
                tuple(earlier.getId(), false),
                tuple(atEnd.getId(), false),
                tuple(later.getId(), true),
                tuple(recorded.getId(), false),
                tuple(canceled.getId(), true),
                tuple(others.getId(), false)
            );
        assertThat(doseRecordRepository.findByDoseIdAndStatus(recorded.getId(), EntityStatus.ACTIVE)).isPresent();
    }

    @Test
    void 자정_직후에_별로_보내면_어제의_것까지_기록이_없거나_취소했고_놓침이_아닌_복용만_삭제된다() {
        var sentToStarAt = LocalDateTime.of(2026, 12, 14, 0, 10);
        var missed = saveDose(LocalDateTime.of(2026, 12, 13, 23, 0));
        var prescriptionId = missed.getPrescriptionId();
        var yesterdays = DoseFixture.saveDose(doseRepository, prescriptionId, LocalDateTime.of(2026, 12, 13, 23, 30));
        var todays = DoseFixture.saveDose(doseRepository, prescriptionId, LocalDateTime.of(2026, 12, 14, 20, 0));
        var recorded = DoseFixture.saveDose(doseRepository, prescriptionId, LocalDateTime.of(2026, 12, 14, 0, 30));
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        doseRecordRepository.saveAndFlush(
            recorded.record(recorderId, DoseRecordType.GIVEN, null, sentToStarAt.minusMinutes(5))
        );
        var canceled = DoseFixture.saveDose(doseRepository, prescriptionId, LocalDateTime.of(2026, 12, 14, 0, 40));
        saveCanceledRecord(canceled, recorderId);

        doseManager.deletePending(List.of(prescriptionId), sentToStarAt);

        assertThat(doseRepository.findAll())
            .extracting(Dose::getId, Dose::isDeleted)
            .containsExactlyInAnyOrder(
                tuple(missed.getId(), false),
                tuple(yesterdays.getId(), true),
                tuple(todays.getId(), true),
                tuple(recorded.getId(), false),
                tuple(canceled.getId(), true)
            );
        assertThat(doseRecordRepository.findByDoseIdAndStatus(recorded.getId(), EntityStatus.ACTIVE)).isPresent();
    }

    /** {@link #saveDose}가 만든 하나뿐인 가족의 id다. */
    private Long savedFamilyId() {
        return familyRepository.findAll()
            .getFirst()
            .getId();
    }

    /** 기록은 저장한 복용과 회원을 가리켜야 한다. CI의 PostgreSQL에는 기록에서 복용과 회원으로 가는 외래 키가 있다. */
    private Dose saveDose(LocalDateTime scheduledAt) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();

        return DoseFixture.saveDose(doseRepository, prescriptionId, scheduledAt);
    }

    private void saveCanceledRecord(Dose dose, Long recorderId) {
        var record = DoseFixture.saveRecord(doseRecordRepository, dose, recorderId);
        dose.cancelRecord(record, recorderId, dose.getScheduledAt());
        doseRecordRepository.saveAndFlush(record);
    }

    private Long savePrescriptionOf(Long familyId, Long petId, PrescriptionFixture fixture) {
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();

        return prescriptionRepository.saveAndFlush(
            fixture
                .petId(petId)
                .medicineId(medicineId)
                .create()
        ).getId();
    }

}
