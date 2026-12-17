package com.yakmeogeotgae.medication.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseGiven;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.dto.command.NewDoseRecord;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@IntegrationTest
@RecordApplicationEvents
@RequiredArgsConstructor
class DoseManagerTest {

    private final DoseManager doseManager;

    private final PrescriptionManager prescriptionManager;
    private final FamilyManager familyManager;

    private final DoseRepository doseRepository;
    private final DoseRecordRepository doseRecordRepository;

    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;

    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;

    private final FamilyRepository familyRepository;

    private final MemberRepository memberRepository;

    @Covers({"161:AC-1", "R-MED-26"})
    @Test
    void 오늘이_먹이는_날인_처방은_복용_시각마다_오늘의_그_시각과_양의_복용이_생긴다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.MIDNIGHT, BigDecimal.ONE),
            new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"))
        );
        var today = LocalDate.now();

        doseManager.scheduleToday();

        assertThat(doseRepository.findAll())
            .extracting(Dose::getPrescriptionId, Dose::getScheduledAt, Dose::getAmount)
            .containsExactlyInAnyOrder(
                tuple(prescriptionId, today.atStartOfDay(), new BigDecimal("1.0")),
                tuple(prescriptionId, today.atTime(20, 0), new BigDecimal("0.5"))
            );
    }

    @Covers("161:AC-12")
    @Test
    void 종료했거나_삭제한_처방은_복용이_생기지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .ended()
                .create()
        );
        var deleted = PrescriptionFixture.prescription()
            .petId(petId)
            .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
            .create();
        deleted.delete(LocalDateTime.now());
        prescriptionRepository.saveAndFlush(deleted);
        var morning = new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE);
        PrescriptionFixture.saveDoseTimes(prescriptionDoseTimeRepository, ended.getId(), morning);
        PrescriptionFixture.saveDoseTimes(prescriptionDoseTimeRepository, deleted.getId(), morning);

        doseManager.scheduleToday();

        assertThat(doseRepository.findAll()).isEmpty();
    }

    @Covers("161:AC-11")
    @Test
    void 시작일이_내일인_처방은_복용이_생기지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var prescriptionId = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .startDate(LocalDate.now().plusDays(1))
                .create()
        ).getId();
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE)
        );

        doseManager.scheduleToday();

        assertThat(doseRepository.findAll()).isEmpty();
    }

    @Covers("161:AC-13")
    @Test
    void 처방을_수정해_뺀_복용_시각의_복용은_생기지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE),
            new DoseTime(LocalTime.of(20, 0), BigDecimal.ONE)
        );
        var onlyMorning = UpdatePrescription.of(
            prescriptionId,
            RepeatType.DAILY,
            null,
            null,
            null,
            null,
            List.of(NewDoseTime.of(LocalTime.of(8, 0), BigDecimal.ONE)),
            null
        );
        prescriptionManager.update(petId, onlyMorning);
        var today = LocalDate.now();

        doseManager.scheduleToday();

        assertThat(doseRepository.findAll())
            .extracting(Dose::getScheduledAt)
            .containsExactly(today.atTime(8, 0));
    }

    @Covers({"161:AC-14", "R-MED-26"})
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
        doseManager.scheduleToday();

        doseManager.scheduleToday();

        assertThat(doseRepository.count()).isOne();
    }

    @Covers({"161:AC-16", "R-MED-26"})
    @Test
    void 삭제한_가족의_처방은_복용이_생기지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE)
        );
        familyManager.delete(familyId, leaderId);

        doseManager.scheduleToday();

        assertThat(doseRepository.findAll()).isEmpty();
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

    @Covers({"164:AC-1", "165:AC-1", "165:AC-2"})
    @ParameterizedTest
    @CsvSource(textBlock = """
        GIVEN,
        SKIPPED,
        SKIPPED, 병원에서 저녁 약은 먹이지 말라고 함
        """)
    void 기록이_없는_복용에_먹임을_기록하거나_건너뛰면_누른_사람과_종류와_사유와_누른_시각의_기록이_저장된다(
        DoseRecordType type,
        String reason
    ) {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));
        var familyId = savedFamilyId();
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        var now = LocalDateTime.of(2026, 12, 14, 7, 55);

        doseManager.record(familyId, dose.getId(), recorderId, NewDoseRecord.of(type, reason), now);

        assertThat(doseRecordRepository.findAll())
            .extracting(
                DoseRecord::getDoseId,
                DoseRecord::getRecorderId,
                DoseRecord::getType,
                DoseRecord::getReason,
                DoseRecord::getRecordedAt
            )
            .containsExactly(tuple(dose.getId(), recorderId, type, reason, now));
    }

    @Covers({"164:AC-6", "165:AC-5", "R-MED-11"})
    @ParameterizedTest
    @EnumSource(DoseRecordType.class)
    void 다른_구성원이_먹임을_기록한_복용에_기록하거나_건너뛰면_먼저_한_기록을_알려_주며_거절하고_기록은_먼저_한_것_하나다(
        DoseRecordType type
    ) {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));
        var familyId = savedFamilyId();
        var sister = memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname("누나")
                .profileIcon(ProfileIcon.ICON_2)
                .create()
        );
        var first = DoseFixture.saveRecord(doseRecordRepository, dose, sister.getId());
        var fatherId = MemberFixture.saveMember(memberRepository).getId();

        assertThatThrownBy(
            () -> doseManager.record(
                familyId,
                dose.getId(),
                fatherId,
                NewDoseRecord.of(type, null),
                LocalDateTime.of(2026, 12, 14, 8, 5)
            )
        )
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DOSE_ALREADY_RECORDED);
                assertThat(e.getData()).isEqualTo(
                    new DoseRecordSummary(
                        DoseRecordType.GIVEN,
                        new Recorder(sister.getId(), "누나", ProfileIcon.ICON_2),
                        LocalDateTime.of(2026, 12, 14, 8, 0),
                        null
                    )
                );
            });
        assertThat(doseRecordRepository.findAll()).extracting(DoseRecord::getId)
            .containsExactly(first.getId());
    }

    @Covers({"165:AC-6", "R-MED-11"})
    @ParameterizedTest
    @EnumSource(DoseRecordType.class)
    void 다른_구성원이_건너뛴_복용에_기록하거나_건너뛰면_먼저_한_건너뛰기를_사유와_함께_알려_주며_거절하고_기록은_먼저_한_것_하나다(
        DoseRecordType type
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
                NewDoseRecord.of(type, null),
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
    }

    @Covers({"187:AC-5", "R-MEMBER-4"})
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

    @Covers({"194:AC-1", "194:AC-4"})
    @ParameterizedTest
    @CsvSource({
        "2026-12-14T07:55",
        "2026-12-14T10:00",
    })
    void 먹임을_기록하면_놓친_복용이어도_먹였다고_한_번_알린다(LocalDateTime now, ApplicationEvents events) {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));
        var familyId = savedFamilyId();
        var recorderId = MemberFixture.saveMember(memberRepository).getId();

        doseManager.record(familyId, dose.getId(), recorderId, NewDoseRecord.of(DoseRecordType.GIVEN, null), now);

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

    @Covers("194:AC-6")
    @Test
    void 먹임_기록을_취소하면_먹였다고_알리지_않는다(ApplicationEvents events) {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        DoseFixture.saveRecord(doseRecordRepository, dose, recorderId);
        var familyId = savedFamilyId();

        doseManager.cancelRecord(familyId, dose.getId(), recorderId, LocalDateTime.of(2026, 12, 14, 8, 5));

        assertThat(events.stream(DoseGiven.class)).isEmpty();
    }

    @Covers("194:AC-7")
    @Test
    void 이미_기록이_있는_복용에_먹임을_기록해_거절하면_먹였다고_알리지_않는다(ApplicationEvents events) {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));
        var familyId = savedFamilyId();
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        DoseFixture.saveRecord(doseRecordRepository, dose, recorderId);
        var now = LocalDateTime.of(2026, 12, 14, 8, 5);

        assertRejected(
            () -> doseManager
                .record(familyId, dose.getId(), recorderId, NewDoseRecord.of(DoseRecordType.GIVEN, null), now),
            ErrorCode.DOSE_ALREADY_RECORDED
        );
        assertThat(events.stream(DoseGiven.class)).isEmpty();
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

    @Covers("162:AC-3")
    @Test
    void 오늘이_먹이는_요일이_아닌_처방은_오늘의_남은_복용이_생기지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var tomorrow = LocalDate.now().plusDays(1).getDayOfWeek();
        var prescription = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(MedicineFixture.saveMedicine(medicineRepository, familyId).getId())
                .repeatRule(new RepeatRule(RepeatType.WEEKDAYS, List.of(tomorrow), null, null, null))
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

    @Covers({"170:AC-1", "170:AC-2", "R-MED-28"})
    @Test
    void 처방의_남은_복용을_삭제하면_기록이_없는_복용_가운데_받은_시각보다_뒤의_것만_삭제된다() {
        var endedAt = LocalDateTime.of(2026, 12, 14, 12, 0);
        var prescriptionId = saveDose(endedAt.minusMinutes(1)).getPrescriptionId();
        DoseFixture.saveDose(doseRepository, prescriptionId, endedAt);
        DoseFixture.saveDose(doseRepository, prescriptionId, endedAt.plusMinutes(1));

        doseManager.deleteRemaining(prescriptionId, endedAt);

        assertThat(doseRepository.findAllByPrescriptionIdInAndStatus(List.of(prescriptionId), EntityStatus.ACTIVE))
            .extracting(Dose::getScheduledAt)
            .containsExactlyInAnyOrder(endedAt.minusMinutes(1), endedAt);
    }

    @Covers({"170:AC-3", "R-MED-28"})
    @ParameterizedTest
    @EnumSource(DoseRecordType.class)
    void 처방의_남은_복용을_삭제해도_받은_시각보다_뒤의_복용에_기록이_있으면_복용과_기록이_남는다(DoseRecordType type) {
        var endedAt = LocalDateTime.of(2026, 12, 14, 12, 0);
        var dose = saveDose(endedAt.plusMinutes(30));
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        var record = doseRecordRepository.saveAndFlush(dose.record(recorderId, type, null, endedAt));
        var unrecorded = DoseFixture.saveDose(doseRepository, dose.getPrescriptionId(), endedAt.plusHours(1));

        doseManager.deleteRemaining(dose.getPrescriptionId(), endedAt);

        assertThat(doseRepository.findById(dose.getId())).get()
            .extracting(Dose::getStatus)
            .isEqualTo(EntityStatus.ACTIVE);
        assertThat(doseRepository.findById(unrecorded.getId())).get()
            .extracting(Dose::getStatus)
            .isEqualTo(EntityStatus.DELETED);
        assertThat(doseRecordRepository.findById(record.getId())).get()
            .extracting(DoseRecord::getStatus)
            .isEqualTo(EntityStatus.ACTIVE);
    }

    @Covers("170:AC-4")
    @Test
    void 처방의_남은_복용을_삭제해도_다른_처방의_복용은_남는다() {
        var endedAt = LocalDateTime.of(2026, 12, 14, 12, 0);
        var other = saveDose(endedAt.plusMinutes(30));
        var ended = saveDose(endedAt.plusMinutes(30));

        doseManager.deleteRemaining(ended.getPrescriptionId(), endedAt);

        assertThat(doseRepository.findById(other.getId())).get()
            .extracting(Dose::getStatus)
            .isEqualTo(EntityStatus.ACTIVE);
    }

    @Covers({"171:AC-1", "R-PET-4"})
    @ParameterizedTest
    @CsvSource({
        "2026-12-14T08:00, 2026-12-14T07:00",
        "2026-12-14T08:00, 2026-12-14T09:00:59",
        "2026-12-13T23:30, 2026-12-14T00:10",
    })
    void 별로_보낸_시각에_기록이_없고_놓침이_아닌_복용은_삭제된다(LocalDateTime scheduledAt, LocalDateTime sentToStarAt) {
        var dose = saveDose(scheduledAt);

        doseManager.deletePending(List.of(dose.getPrescriptionId()), sentToStarAt);

        assertThat(doseRepository.findAll()).extracting(Dose::isDeleted)
            .containsExactly(true);
    }

    @Covers({"171:AC-2", "R-PET-4"})
    @Test
    void 별로_보낸_시각에_놓침인_복용은_남는다() {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 8, 0));

        doseManager.deletePending(List.of(dose.getPrescriptionId()), LocalDateTime.of(2026, 12, 14, 9, 1));

        assertThat(doseRepository.findAll()).extracting(Dose::isDeleted)
            .containsExactly(false);
    }

    @Covers({"171:AC-3", "R-PET-6"})
    @ParameterizedTest
    @EnumSource(DoseRecordType.class)
    void 먹였거나_건너뛴_복용은_예정_시각이_별로_보낸_시각_뒤여도_복용과_기록이_남는다(DoseRecordType type) {
        var dose = saveDose(LocalDateTime.of(2026, 12, 14, 20, 0));
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        var sentToStarAt = LocalDateTime.of(2026, 12, 14, 19, 30);
        doseRecordRepository.saveAndFlush(dose.record(recorderId, type, null, sentToStarAt.minusMinutes(10)));

        doseManager.deletePending(List.of(dose.getPrescriptionId()), sentToStarAt);

        assertThat(doseRepository.findAll()).extracting(Dose::isDeleted)
            .containsExactly(false);
        assertThat(doseRecordRepository.findAll()).extracting(DoseRecord::isDeleted)
            .containsExactly(false);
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

}
