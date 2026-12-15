package com.yakmeogeotgae.medication.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseMark;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.dto.command.NewDoseRecord;
import com.yakmeogeotgae.medication.dto.query.FindDose;
import com.yakmeogeotgae.medication.dto.query.FindDoseMark;
import com.yakmeogeotgae.medication.dto.result.DailyDoseMark;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary.Recorder;
import com.yakmeogeotgae.medication.dto.result.DoseWithRecord;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class DoseServiceTest {

    private final DoseService doseService;

    private final DoseRepository doseRepository;

    private final DoseRecordRepository doseRecordRepository;

    private final PrescriptionRepository prescriptionRepository;

    private final MedicineRepository medicineRepository;

    private final PetRepository petRepository;

    private final FamilyManager familyManager;

    private final MemberRepository memberRepository;

    private final JdbcTemplate jdbcTemplate;

    @Covers({"163:AC-1", "163:AC-5", "R-MED-12"})
    @Test
    void 가족장이_아닌_구성원도_날짜_없이_보면_함께_있는_반려동물마다_오늘의_복용이_예정_시각이_이른_것부터_반려동물과_약과_상태를_가진다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = PetFixture.savePet(petRepository, familyId, "나비").getId();
        var apoquel = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var borisPrescription = PrescriptionFixture.savePrescription(prescriptionRepository, bori, apoquel).getId();
        var nabisPrescription = PrescriptionFixture.savePrescription(prescriptionRepository, nabi, apoquel).getId();
        var today = LocalDate.now();
        var borisDose = DoseFixture.saveDose(doseRepository, borisPrescription, today.atTime(23, 59)).getId();
        var nabisDose = DoseFixture.saveDose(doseRepository, nabisPrescription, today.atTime(23, 58)).getId();

        var doses = doseService.findDoses(memberId, familyId, FindDose.of(null, null));

        assertThat(doses)
            .extracting(
                doseWithRecord -> doseWithRecord.dose().getId(),
                doseWithRecord -> doseWithRecord.pet().getId(),
                doseWithRecord -> doseWithRecord.prescription().getId(),
                doseWithRecord -> doseWithRecord.medicine().getId(),
                DoseWithRecord::progressStatus
            )
            .containsExactly(
                tuple(nabisDose, nabi, nabisPrescription, apoquel, DoseProgressStatus.PENDING),
                tuple(borisDose, bori, borisPrescription, apoquel, DoseProgressStatus.PENDING)
            );
    }

    @Covers({"163:AC-2", "163:AC-4"})
    @Test
    void 지난_날짜를_고르면_그날의_복용만_지금_시각의_상태로_있다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();
        var yesterday = LocalDate.now().minusDays(1);
        var yesterdays = DoseFixture.saveDose(doseRepository, prescriptionId, yesterday.atTime(8, 0)).getId();
        DoseFixture.saveDose(doseRepository, prescriptionId, yesterday.plusDays(1).atTime(23, 59));

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(null, yesterday));

        assertThat(doses).extracting(doseWithRecord -> doseWithRecord.dose().getId(), DoseWithRecord::progressStatus)
            .containsExactly(tuple(yesterdays, DoseProgressStatus.MISSED));
    }

    @Covers({"163:AC-6", "163:AC-8"})
    @Test
    void 별로_보낸_반려동물을_고르면_그_반려동물의_그날_복용만_있다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var nabi = petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .name("나비")
                .inStar()
                .create()
        ).getId();
        var apoquel = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var borisPrescription = PrescriptionFixture.savePrescription(prescriptionRepository, bori, apoquel).getId();
        var nabisPrescription = PrescriptionFixture.savePrescription(prescriptionRepository, nabi, apoquel).getId();
        var yesterday = LocalDate.now().minusDays(1);
        DoseFixture.saveDose(doseRepository, borisPrescription, yesterday.atTime(8, 0));
        var nabisDose = DoseFixture.saveDose(doseRepository, nabisPrescription, yesterday.atTime(8, 0)).getId();

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(nabi, yesterday));

        assertThat(doses)
            .extracting(doseWithRecord -> doseWithRecord.dose().getId(), doseWithRecord -> doseWithRecord.pet().getId())
            .containsExactly(tuple(nabisDose, nabi));
    }

    @Covers("163:AC-11")
    @Test
    void 앞날을_고르면_빈_목록이다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();
        var today = LocalDate.now();
        DoseFixture.saveDose(doseRepository, prescriptionId, today.atTime(23, 59));

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(null, today.plusDays(1)));

        assertThat(doses).isEmpty();
    }

    @Covers("163:AC-11")
    @Test
    void 반려동물이_없는_가족은_빈_목록이다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(null, null));

        assertThat(doses).isEmpty();
    }

    @Covers({"164:AC-8", "164:AC-9"})
    @Test
    void 아직_먹이지_않을_때의_복용에_먹임을_기록했으면_목록에서_먹임이고_누른_사람의_기록이_있으며_기록이_없는_복용에는_기록이_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var prescriptionId = savePrescription(familyId);
        var today = LocalDate.now();
        var recorded = DoseFixture.saveDose(doseRepository, prescriptionId, today.atTime(23, 59));
        var notRecorded = DoseFixture.saveDose(doseRepository, prescriptionId, today.atTime(23, 58));
        var father = memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname("아빠")
                .profileIcon(ProfileIcon.ICON_1)
                .create()
        );
        DoseFixture.saveRecord(doseRecordRepository, recorded, father.getId());

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(null, today));

        assertThat(doses)
            .extracting(
                doseWithRecord -> doseWithRecord.dose().getId(),
                DoseWithRecord::progressStatus,
                DoseWithRecord::record
            )
            .containsExactly(
                tuple(notRecorded.getId(), DoseProgressStatus.PENDING, null),
                tuple(
                    recorded.getId(),
                    DoseProgressStatus.GIVEN,
                    new DoseRecordSummary(
                        DoseRecordType.GIVEN,
                        new Recorder(father.getId(), "아빠", ProfileIcon.ICON_1),
                        today.atTime(23, 59),
                        null
                    )
                )
            );
    }

    @Covers("164:AC-8")
    @Test
    void 놓친_때가_지난_복용에_먹임을_기록했으면_목록에서_먹임이다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var yesterday = LocalDate.now().minusDays(1);
        var dose = DoseFixture.saveDose(doseRepository, savePrescription(familyId), yesterday.atTime(8, 0));
        DoseFixture.saveRecord(doseRecordRepository, dose, leaderId);

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(null, yesterday));

        assertThat(doses).extracting(DoseWithRecord::progressStatus)
            .containsExactly(DoseProgressStatus.GIVEN);
    }

    @Covers({"165:AC-7", "R-MED-16"})
    @Test
    void 놓친_때가_지난_복용을_건너뛰었으면_목록에서_건너뜀이고_누른_사람과_사유가_있는_기록이_있다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var yesterday = LocalDate.now().minusDays(1);
        var dose = DoseFixture.saveDose(doseRepository, savePrescription(familyId), yesterday.atTime(8, 0));
        var sister = memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname("누나")
                .profileIcon(ProfileIcon.ICON_2)
                .create()
        );
        DoseFixture.saveSkip(doseRecordRepository, dose, sister.getId(), "병원에서 아침 약은 먹이지 말라고 함");

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(null, yesterday));

        assertThat(doses)
            .extracting(DoseWithRecord::progressStatus, DoseWithRecord::record)
            .containsExactly(
                tuple(
                    DoseProgressStatus.SKIPPED,
                    new DoseRecordSummary(
                        DoseRecordType.SKIPPED,
                        new Recorder(sister.getId(), "누나", ProfileIcon.ICON_2),
                        yesterday.atTime(8, 0),
                        "병원에서 아침 약은 먹이지 말라고 함"
                    )
                )
            );
    }

    @Covers({"165:AC-1", "165:AC-2"})
    @Test
    void 가족장이_아닌_구성원이_사유와_함께_건너뛰면_요청한_회원이_누른_사람이고_요청을_받은_시각이_누른_시각인_사유가_있는_기록이_돌아온다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var sister = memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname("누나")
                .profileIcon(ProfileIcon.ICON_2)
                .create()
        );
        FamilyMemberRows.insert(jdbcTemplate, familyId, sister.getId());
        var doseId = saveDoseOpenNow(familyId).getId();
        var before = LocalDateTime.now();

        var record = doseService.recordDose(
            sister.getId(),
            familyId,
            doseId,
            NewDoseRecord.of(DoseRecordType.SKIPPED, "병원에서 저녁 약은 먹이지 말라고 함")
        );

        assertThat(record.type()).isEqualTo(DoseRecordType.SKIPPED);
        assertThat(record.recorder()).isEqualTo(new Recorder(sister.getId(), "누나", ProfileIcon.ICON_2));
        assertThat(record.recordedAt()).isBetween(before, LocalDateTime.now());
        assertThat(record.reason()).isEqualTo("병원에서 저녁 약은 먹이지 말라고 함");
    }

    @Covers("164:AC-1")
    @Test
    void 가족장이_아닌_구성원이_먹임을_기록하면_요청한_회원이_누른_사람이고_요청을_받은_시각이_누른_시각인_기록이_돌아온다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var father = memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname("아빠")
                .profileIcon(ProfileIcon.ICON_1)
                .create()
        );
        FamilyMemberRows.insert(jdbcTemplate, familyId, father.getId());
        var doseId = saveDoseOpenNow(familyId).getId();
        var before = LocalDateTime.now();

        var record = doseService
            .recordDose(father.getId(), familyId, doseId, NewDoseRecord.of(DoseRecordType.GIVEN, null));

        assertThat(record.type()).isEqualTo(DoseRecordType.GIVEN);
        assertThat(record.recorder()).isEqualTo(new Recorder(father.getId(), "아빠", ProfileIcon.ICON_1));
        assertThat(record.recordedAt()).isBetween(before, LocalDateTime.now());
    }

    @Covers({"164:AC-12", "165:AC-8"})
    @Test
    void 구성원이_아닌_회원이_먹임을_기록하면_리소스를_찾을_수_없다고_거절하고_기록이_없다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();
        var doseId = saveDoseOpenNow(familyId).getId();

        assertRejected(
            () -> doseService.recordDose(outsiderId, familyId, doseId, NewDoseRecord.of(DoseRecordType.GIVEN, null)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(doseRecordRepository.count()).isZero();
    }

    @Covers({"164:AC-7", "R-MED-11"})
    @Test
    void 두_구성원이_같은_복용에_동시에_먹임을_기록하면_하나만_기록하고_다른_하나는_이미_기록했다고_거절한다() throws Exception {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var doseId = saveDoseOpenNow(familyId).getId();
        var recorders = List.of(leaderId, memberId);
        var ready = new CountDownLatch(recorders.size());
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(recorders.size());
        try {
            var futures = new ArrayList<Future<Object>>();
            for (Long recorderId : recorders) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        return doseService.recordDose(
                            recorderId,
                            familyId,
                            doseId,
                            NewDoseRecord.of(DoseRecordType.GIVEN, null)
                        );
                    } catch (CustomException e) {
                        return e.getErrorCode();
                    }
                }));
            }
            ready.await(10, TimeUnit.SECONDS);
            start.countDown();

            var outcomes = new ArrayList<Object>();
            for (Future<Object> future : futures) {
                outcomes.add(future.get(30, TimeUnit.SECONDS));
            }

            assertThat(outcomes).filteredOn(DoseRecordSummary.class::isInstance).hasSize(1);
            assertThat(outcomes).filteredOn(ErrorCode.class::isInstance)
                .containsExactly(ErrorCode.DOSE_ALREADY_RECORDED);
            assertThat(doseRecordRepository.count()).isOne();
        } finally {
            executor.shutdownNow();
        }
    }

    @Covers("163:AC-13")
    @Test
    void 구성원이_아닌_회원이_복용_목록을_보면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();
        PetFixture.savePet(petRepository, familyId);

        assertRejected(
            () -> doseService.findDoses(outsiderId, familyId, FindDose.of(null, null)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
    }

    @Covers({"166:AC-1", "R-MED-15"})
    @Test
    void 가족장이_아닌_구성원이_자신이_남긴_먹임을_취소하면_그_복용에_기록이_없다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var fatherId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, fatherId);
        var dose = saveDoseOpenNow(familyId);
        DoseFixture.saveRecord(doseRecordRepository, dose, fatherId);

        doseService.cancelDoseRecord(fatherId, familyId, dose.getId());

        assertThat(doseRecordRepository.findAll()).extracting(DoseRecord::isDeleted)
            .containsExactly(true);
    }

    @Covers({"166:AC-2", "R-MED-16"})
    @Test
    void 기록을_취소한_복용을_목록에서_보면_기록이_없고_기록이_없는_복용의_상태다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var dose = saveDoseOpenNow(familyId);
        DoseFixture.saveRecord(doseRecordRepository, dose, leaderId);
        doseService.cancelDoseRecord(leaderId, familyId, dose.getId());

        var doses = doseService.findDoses(leaderId, familyId, FindDose.of(null, null));

        assertThat(doses).extracting(DoseWithRecord::progressStatus, DoseWithRecord::record)
            .containsExactly(tuple(DoseProgressStatus.PENDING, null));
    }

    @Covers({"166:AC-3", "R-MED-11"})
    @Test
    void 기록을_취소한_복용에_다른_구성원이_먹임을_기록하면_그_구성원의_새_기록이_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var fatherId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, fatherId);
        var dose = saveDoseOpenNow(familyId);
        DoseFixture.saveRecord(doseRecordRepository, dose, fatherId);
        doseService.cancelDoseRecord(fatherId, familyId, dose.getId());

        doseService.recordDose(leaderId, familyId, dose.getId(), NewDoseRecord.of(DoseRecordType.GIVEN, null));

        assertThat(doseRecordRepository.findAll())
            .filteredOn(DoseRecord::isActive)
            .extracting(DoseRecord::getRecorderId)
            .containsExactly(leaderId);
    }

    @Covers("166:AC-8")
    @Test
    void 구성원이_아닌_회원이_기록을_취소하면_리소스를_찾을_수_없다고_거절하고_기록이_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();
        var dose = saveDoseOpenNow(familyId);
        DoseFixture.saveRecord(doseRecordRepository, dose, leaderId);

        assertRejected(
            () -> doseService.cancelDoseRecord(outsiderId, familyId, dose.getId()),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(doseRecordRepository.findAll()).extracting(DoseRecord::isDeleted)
            .containsExactly(false);
    }

    @Covers({"168:AC-1", "168:AC-4", "168:AC-6", "168:AC-8"})
    @Test
    void 가족장이_아닌_구성원이_달을_골라_보면_함께_있는_반려동물의_복용을_합쳐_표시가_있는_날만_날짜가_이른_것부터_있다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var bori = savePrescription(familyId, "보리", "아포퀠 5.4mg");
        var nabi = savePrescription(familyId, "나비", "넥스가드");
        var month = YearMonth.now().minusMonths(1);
        var borisSecond = DoseFixture.saveDose(doseRepository, bori, month.atDay(2).atTime(8, 0));
        DoseFixture.saveRecord(doseRecordRepository, borisSecond, leaderId);
        DoseFixture.saveDose(doseRepository, nabi, month.atDay(2).atTime(8, 0));
        var borisFirst = DoseFixture.saveDose(doseRepository, bori, month.atDay(1).atTime(8, 0));
        DoseFixture.saveRecord(doseRecordRepository, borisFirst, leaderId);
        var nabisFirst = DoseFixture.saveDose(doseRepository, nabi, month.atDay(1).atTime(8, 0));
        DoseFixture.saveSkip(doseRecordRepository, nabisFirst, leaderId, null);

        var marks = doseService.findDoseMarks(memberId, familyId, FindDoseMark.of(null, month));

        assertThat(marks).extracting(DailyDoseMark::date, DailyDoseMark::mark)
            .containsExactly(tuple(month.atDay(1), DoseMark.COMPLETED), tuple(month.atDay(2), DoseMark.MISSED));
    }

    @Covers("168:AC-2")
    @Test
    void 달_없이_보면_이번_달의_표시가_있다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var prescriptionId = savePrescription(familyId);
        var today = LocalDate.now();
        var todays = DoseFixture.saveDose(doseRepository, prescriptionId, today.atStartOfDay());
        DoseFixture.saveRecord(doseRecordRepository, todays, leaderId);
        DoseFixture.saveDose(doseRepository, prescriptionId, today.withDayOfMonth(1).minusDays(1).atTime(8, 0));

        var marks = doseService.findDoseMarks(leaderId, familyId, FindDoseMark.of(null, null));

        assertThat(marks).extracting(DailyDoseMark::date, DailyDoseMark::mark)
            .containsExactly(tuple(today, DoseMark.COMPLETED));
    }

    @Covers({"168:AC-1", "168:AC-5"})
    @Test
    void 놓침_없이_아직_먹이지_않음이_남은_날은_결과에_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var prescriptionId = savePrescription(familyId);
        var today = LocalDate.now();
        var recorded = DoseFixture.saveDose(doseRepository, prescriptionId, today.atStartOfDay());
        DoseFixture.saveRecord(doseRecordRepository, recorded, leaderId);
        DoseFixture.saveDose(doseRepository, prescriptionId, today.atTime(23, 59));

        var marks = doseService.findDoseMarks(leaderId, familyId, FindDoseMark.of(null, null));

        assertThat(marks).isEmpty();
    }

    @Covers("168:AC-9")
    @Test
    void 반려동물_하나를_고르면_그_반려동물의_복용만으로_표시를_정한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var boriId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var apoquel = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PrescriptionFixture.savePrescription(prescriptionRepository, boriId, apoquel).getId();
        var nabi = savePrescription(familyId, "나비", "넥스가드");
        var month = YearMonth.now().minusMonths(1);
        var borisDose = DoseFixture.saveDose(doseRepository, bori, month.atDay(1).atTime(8, 0));
        DoseFixture.saveRecord(doseRecordRepository, borisDose, leaderId);
        DoseFixture.saveDose(doseRepository, nabi, month.atDay(1).atTime(8, 0));

        var marks = doseService.findDoseMarks(leaderId, familyId, FindDoseMark.of(boriId, month));

        assertThat(marks).extracting(DailyDoseMark::date, DailyDoseMark::mark)
            .containsExactly(tuple(month.atDay(1), DoseMark.COMPLETED));
    }

    @Covers("168:AC-7")
    @Test
    void 그_달에_복용이_없으면_표시가_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var month = YearMonth.now().minusMonths(1);
        DoseFixture.saveDose(doseRepository, savePrescription(familyId), month.atDay(1).atTime(8, 0));

        var marks = doseService.findDoseMarks(leaderId, familyId, FindDoseMark.of(null, month.minusMonths(1)));

        assertThat(marks).isEmpty();
    }

    @Covers("168:AC-7")
    @Test
    void 반려동물이_없는_가족은_표시가_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();

        var marks = doseService.findDoseMarks(leaderId, familyId, FindDoseMark.of(null, null));

        assertThat(marks).isEmpty();
    }

    @Covers("168:AC-15")
    @Test
    void 구성원이_아닌_회원이_복용_달력을_보면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var outsiderId = MemberFixture.saveMember(memberRepository).getId();
        PetFixture.savePet(petRepository, familyId);

        assertRejected(
            () -> doseService.findDoseMarks(outsiderId, familyId, FindDoseMark.of(null, null)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
    }

    /** 지금 기록할 수 있도록 예정 시각을 지금의 분으로 둔다. */
    private Dose saveDoseOpenNow(Long familyId) {
        var scheduledAt = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);

        return DoseFixture.saveDose(doseRepository, savePrescription(familyId), scheduledAt);
    }

    private Long savePrescription(Long familyId) {
        var petId = PetFixture.savePet(petRepository, familyId).getId();

        return PrescriptionFixture.savePrescription(
            prescriptionRepository,
            petId,
            MedicineFixture.saveMedicine(medicineRepository, familyId).getId()
        ).getId();
    }

    private Long savePrescription(Long familyId, String petName, String medicineName) {
        var petId = PetFixture.savePet(petRepository, familyId, petName).getId();
        var medicineId = medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .name(medicineName)
                .create()
        ).getId();

        return PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
    }

}
