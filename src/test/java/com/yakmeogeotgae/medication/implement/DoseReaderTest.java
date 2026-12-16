package com.yakmeogeotgae.medication.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.dto.result.DoseDetail;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary.Recorder;
import com.yakmeogeotgae.medication.dto.result.DoseToNudge;
import com.yakmeogeotgae.medication.dto.result.DoseToRemind;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.domain.PetSentToStar;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
@RequiredArgsConstructor
class DoseReaderTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 14);

    private final DoseReader doseReader;
    private final PrescriptionManager prescriptionManager;
    private final DoseRepository doseRepository;
    private final DoseRecordRepository doseRecordRepository;
    private final TransactionTemplate transactionTemplate;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers("163:AC-2")
    @Test
    void 그날의_복용을_찾으면_그날_0시부터_다음_날_0시_전까지의_복용만_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리");
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, bori.getId(), medicineId)
            .getId();
        var midnight = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atStartOfDay());
        var lastMinute = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(23, 59));
        DoseFixture.saveDose(doseRepository, prescriptionId, DATE.minusDays(1).atTime(23, 59));
        DoseFixture.saveDose(doseRepository, prescriptionId, DATE.plusDays(1).atStartOfDay());
        var deleted = DoseFixture.dose()
            .prescriptionId(prescriptionId)
            .scheduledAt(DATE.atTime(12, 0))
            .create();
        deleted.delete(DATE.atTime(9, 0));
        doseRepository.saveAndFlush(deleted);

        var details = doseReader.findDetailsOn(List.of(bori), DATE, DATE.atTime(12, 0));

        assertThat(details).extracting(detail -> detail.dose().getId())
            .containsExactlyInAnyOrder(midnight.getId(), lastMinute.getId());
    }

    @Covers("163:AC-1")
    @Test
    void 반려동물_여럿의_그날_복용을_찾으면_각자의_반려동물과_처방과_약을_가지고_예정_시각이_이른_것부터_같은_시각은_먼저_만든_것부터_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var apoquel = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var heart = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리");
        var nabi = PetFixture.savePet(petRepository, familyId, "나비");
        var choco = PetFixture.savePet(petRepository, familyId, "초코");
        var boris = PrescriptionFixture.savePrescription(prescriptionRepository, bori.getId(), apoquel).getId();
        var nabis = PrescriptionFixture.savePrescription(prescriptionRepository, nabi.getId(), heart).getId();
        var chocos = PrescriptionFixture.savePrescription(prescriptionRepository, choco.getId(), apoquel).getId();
        var evening = DoseFixture.saveDose(doseRepository, boris, DATE.atTime(20, 0)).getId();
        var morning = DoseFixture.saveDose(doseRepository, nabis, DATE.atTime(8, 0)).getId();
        var sameMorning = DoseFixture.saveDose(doseRepository, boris, DATE.atTime(8, 0)).getId();
        DoseFixture.saveDose(doseRepository, chocos, DATE.atTime(7, 0));

        var details = doseReader.findDetailsOn(List.of(bori, nabi), DATE, DATE.atTime(12, 0));

        assertThat(details)
            .extracting(
                detail -> detail.dose().getId(),
                detail -> detail.pet().getId(),
                detail -> detail.prescription().getId(),
                detail -> detail.medicine().getId(),
                DoseDetail::progressStatus
            )
            .containsExactly(
                tuple(morning, nabi.getId(), nabis, heart, DoseProgressStatus.MISSED),
                tuple(sameMorning, bori.getId(), boris, apoquel, DoseProgressStatus.MISSED),
                tuple(evening, bori.getId(), boris, apoquel, DoseProgressStatus.PENDING)
            );
    }

    @Covers({"163:AC-9", "163:AC-10"})
    @Test
    void 그날의_복용을_찾으면_종료한_처방의_복용은_있고_삭제한_처방의_복용은_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리");
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(bori.getId())
                .medicineId(medicineId)
                .ended()
                .create()
        ).getId();
        var deleted = PrescriptionFixture.prescription()
            .petId(bori.getId())
            .medicineId(medicineId)
            .ended()
            .create();
        deleted.delete(DATE.atTime(9, 0));
        var deletedId = prescriptionRepository.saveAndFlush(deleted).getId();
        var endedDose = DoseFixture.saveDose(doseRepository, ended, DATE.atTime(8, 0)).getId();
        DoseFixture.saveDose(doseRepository, deletedId, DATE.atTime(8, 0));

        var details = doseReader.findDetailsOn(List.of(bori), DATE, DATE.atTime(12, 0));

        assertThat(details).extracting(detail -> detail.dose().getId())
            .containsExactly(endedDose);
    }

    @Covers("164:AC-3")
    @Test
    void 종료한_처방이나_별로_보낸_반려동물의_복용도_기록하려고_찾는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var boriId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(boriId)
                .medicineId(medicineId)
                .ended()
                .create()
        ).getId();
        var nabiId = petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .name("나비")
                .inStar()
                .create()
        ).getId();
        var nabisPrescription = PrescriptionFixture.savePrescription(prescriptionRepository, nabiId, medicineId)
            .getId();
        var endedDose = DoseFixture.saveDose(doseRepository, ended, DATE.atTime(8, 0)).getId();
        var nabisDose = DoseFixture.saveDose(doseRepository, nabisPrescription, DATE.atTime(8, 0)).getId();

        var found = transactionTemplate.execute(
            status -> List.of(
                doseReader.findToChangeRecord(familyId, endedDose),
                doseReader.findToChangeRecord(familyId, nabisDose)
            )
        );

        assertThat(found).extracting(Dose::getId)
            .containsExactly(endedDose, nabisDose);
    }

    @Covers({"164:AC-11", "165:AC-8", "166:AC-7"})
    @Test
    void 삭제한_복용이나_삭제한_처방의_복용이나_다른_가족의_복용을_기록하려고_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = savePrescription(familyId, medicineId, "보리");
        var deletedDose = DoseFixture.dose()
            .prescriptionId(prescriptionId)
            .create();
        deletedDose.delete(DATE.atTime(9, 0));
        var deletedDoseId = doseRepository.saveAndFlush(deletedDose).getId();
        var deletedPrescription = PrescriptionFixture.prescription()
            .petId(PetFixture.savePet(petRepository, familyId, "나비").getId())
            .medicineId(medicineId)
            .create();
        deletedPrescription.delete(DATE.atTime(9, 0));
        var deletedPrescriptionId = prescriptionRepository.saveAndFlush(deletedPrescription).getId();
        var doseOfDeletedPrescription = DoseFixture.saveDose(doseRepository, deletedPrescriptionId, DATE.atTime(8, 0))
            .getId();
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var otherFamilysDose = DoseFixture.saveDose(
            doseRepository,
            savePrescription(
                otherFamilyId,
                MedicineFixture.saveMedicine(medicineRepository, otherFamilyId).getId(),
                "초코"
            ),
            DATE.atTime(8, 0)
        ).getId();

        for (Long doseId : List.of(deletedDoseId, doseOfDeletedPrescription, otherFamilysDose)) {
            assertRejected(
                () -> transactionTemplate.execute(status -> doseReader.findToChangeRecord(familyId, doseId)),
                ErrorCode.DEFAULT_NOT_FOUND
            );
        }
    }

    @Covers("166:AC-6")
    @Test
    void 기록이_없거나_취소한_기록만_있는_복용의_기록을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = savePrescription(familyId, medicineId, "보리");
        var notRecorded = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(8, 0)).getId();
        var canceled = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(20, 0));
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        var record = DoseFixture.saveRecord(doseRecordRepository, canceled, recorderId);
        canceled.cancelRecord(record, recorderId, DATE.atTime(20, 5));
        doseRecordRepository.saveAndFlush(record);

        for (Long doseId : List.of(notRecorded, canceled.getId())) {
            assertRejected(() -> doseReader.findRecord(doseId), ErrorCode.DEFAULT_NOT_FOUND);
        }
    }

    @Covers({"164:AC-9", "164:AC-10", "166:AC-9", "R-MEMBER-4"})
    @Test
    void 그날의_복용을_찾으면_기록이_있는_복용에만_기록이_있고_누른_사람의_회원_id와_지금_닉네임과_프로필_아이콘이나_id_없는_탈퇴한_회원이다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리");
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, bori.getId(), medicineId)
            .getId();
        var morning = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(8, 0));
        var evening = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(20, 0));
        var night = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(23, 0));
        var renamed = MemberFixture.saveMember(memberRepository);
        var withdrawn = MemberFixture.saveMember(memberRepository);
        DoseFixture.saveRecord(doseRecordRepository, morning, renamed.getId());
        DoseFixture.saveRecord(doseRecordRepository, evening, withdrawn.getId());
        renamed.changeNickname(new Nickname("아빠"));
        renamed.changeProfileIcon(ProfileIcon.ICON_2);
        memberRepository.saveAndFlush(renamed);
        withdrawn.withdraw(DATE.atTime(21, 0));
        memberRepository.saveAndFlush(withdrawn);

        var details = doseReader.findDetailsOn(List.of(bori), DATE, DATE.atTime(23, 30));

        assertThat(details)
            .extracting(detail -> detail.dose().getId(), DoseDetail::record)
            .containsExactly(
                tuple(
                    morning.getId(),
                    new DoseRecordSummary(
                        DoseRecordType.GIVEN,
                        new Recorder(renamed.getId(), "아빠", ProfileIcon.ICON_2),
                        DATE.atTime(8, 0),
                        null
                    )
                ),
                tuple(
                    evening.getId(),
                    new DoseRecordSummary(
                        DoseRecordType.GIVEN,
                        new Recorder(null, "탈퇴한 회원", null),
                        DATE.atTime(20, 0),
                        null
                    )
                ),
                tuple(night.getId(), null)
            );
    }

    @Covers({"168:AC-1", "168:AC-13"})
    @Test
    void 한_달의_복용을_찾으면_1일_0시부터_다음_달_1일_0시_전까지의_삭제하지_않은_복용만_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리");
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, bori.getId(), medicineId)
            .getId();
        var month = YearMonth.of(2026, 12);
        var first = DoseFixture.saveDose(doseRepository, prescriptionId, month.atDay(1).atStartOfDay());
        var last = DoseFixture.saveDose(doseRepository, prescriptionId, month.atEndOfMonth().atTime(23, 59));
        DoseFixture.saveDose(doseRepository, prescriptionId, month.atDay(1).atStartOfDay().minusMinutes(1));
        DoseFixture.saveDose(doseRepository, prescriptionId, month.plusMonths(1).atDay(1).atStartOfDay());
        var deleted = DoseFixture.dose()
            .prescriptionId(prescriptionId)
            .scheduledAt(month.atDay(15).atTime(8, 0))
            .create();
        deleted.delete(DATE.atTime(9, 0));
        doseRepository.saveAndFlush(deleted);

        var doses = doseReader.findScheduledIn(List.of(bori), month);

        assertThat(doses).extracting(Dose::getId)
            .containsExactlyInAnyOrder(first.getId(), last.getId());
    }

    @Covers({"168:AC-12", "168:AC-13"})
    @Test
    void 반려동물들의_한_달_복용을_찾으면_종료한_처방의_복용은_있고_삭제한_처방과_다른_반려동물의_복용은_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리");
        var nabi = PetFixture.savePet(petRepository, familyId, "나비");
        var choco = PetFixture.savePet(petRepository, familyId, "초코");
        var month = YearMonth.of(2026, 12);
        var active = PrescriptionFixture.savePrescription(prescriptionRepository, bori.getId(), medicineId).getId();
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(nabi.getId())
                .medicineId(medicineId)
                .ended()
                .create()
        ).getId();
        var deleted = PrescriptionFixture.prescription()
            .petId(bori.getId())
            .medicineId(medicineId)
            .create();
        deleted.delete(DATE.atTime(9, 0));
        var deletedId = prescriptionRepository.saveAndFlush(deleted).getId();
        var chocos = PrescriptionFixture.savePrescription(prescriptionRepository, choco.getId(), medicineId).getId();
        var activeDose = DoseFixture.saveDose(doseRepository, active, month.atDay(10).atTime(8, 0));
        var endedDose = DoseFixture.saveDose(doseRepository, ended, month.atDay(10).atTime(8, 0));
        DoseFixture.saveDose(doseRepository, deletedId, month.atDay(10).atTime(8, 0));
        DoseFixture.saveDose(doseRepository, chocos, month.atDay(10).atTime(8, 0));

        var doses = doseReader.findScheduledIn(List.of(bori, nabi), month);

        assertThat(doses).extracting(Dose::getId)
            .containsExactlyInAnyOrder(activeDose.getId(), endedDose.getId());
    }

    @Covers("168:AC-4")
    @Test
    void 복용들의_기록의_종류를_찾으면_기록이_있는_복용만_먹임이나_건너뛰기로_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = savePrescription(familyId, medicineId, "보리");
        var given = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(8, 0));
        var skipped = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(20, 0));
        var notRecorded = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(23, 0));
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        DoseFixture.saveRecord(doseRecordRepository, given, recorderId);
        DoseFixture.saveSkip(doseRecordRepository, skipped, recorderId, null);

        var recordTypes = doseReader.findRecordTypes(List.of(given, skipped, notRecorded));

        assertThat(recordTypes).containsExactlyInAnyOrderEntriesOf(
            Map.of(given.getId(), DoseRecordType.GIVEN, skipped.getId(), DoseRecordType.SKIPPED)
        );
    }

    @Covers({"172:AC-1", "R-MED-10"})
    @ParameterizedTest
    @EnumSource(DoseRecordType.class)
    void 처방들의_복용_하나에_먹임이나_건너뛰기_기록이_있으면_기록이_있다(DoseRecordType type) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = savePrescription(familyId, medicineId, "보리");
        var nabi = savePrescription(familyId, medicineId, "나비");
        DoseFixture.saveDose(doseRepository, bori, DATE.atTime(8, 0));
        var recorded = DoseFixture.saveDose(doseRepository, nabi, DATE.atTime(8, 0));
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        doseRecordRepository.saveAndFlush(recorded.record(recorderId, type, null, DATE.atTime(8, 0)));

        var exists = doseReader.existsRecordOfPrescriptions(List.of(bori, nabi));

        assertThat(exists).isTrue();
    }

    @Covers({"172:AC-2", "172:AC-3", "172:AC-4"})
    @Test
    void 처방의_복용에_기록이_없거나_취소한_기록만_있으면_다른_처방에_기록이_있어도_기록이_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = savePrescription(familyId, medicineId, "보리");
        var nabi = savePrescription(familyId, medicineId, "나비");
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        DoseFixture.saveDose(doseRepository, bori, DATE.atTime(8, 0));
        var canceled = DoseFixture.saveDose(doseRepository, bori, DATE.atTime(20, 0));
        var record = DoseFixture.saveRecord(doseRecordRepository, canceled, recorderId);
        canceled.cancelRecord(record, recorderId, DATE.atTime(20, 5));
        doseRecordRepository.saveAndFlush(record);
        var nabisDose = DoseFixture.saveDose(doseRepository, nabi, DATE.atTime(8, 0));
        DoseFixture.saveRecord(doseRecordRepository, nabisDose, recorderId);

        var exists = doseReader.existsRecordOfPrescriptions(List.of(bori));

        assertThat(exists).isFalse();
    }

    @Covers({"195:AC-1", "195:AC-5", "195:AC-7"})
    @Test
    void 알릴_복용을_찾으면_지금이_예정_시각인_복용과_놓침이_되는_복용이_알림에_쓸_값과_함께_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var nexgard = medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(familyId)
                .name("넥스가드")
                .unit(DoseUnit.TABLET)
                .create()
        ).getId();
        var syrup = medicineRepository.saveAndFlush(
            MedicineFixture.medicine()
                .familyId(otherFamilyId)
                .name("기침약")
                .unit(DoseUnit.ML)
                .create()
        ).getId();
        var kongi = savePrescription(familyId, nexgard, "콩이");
        var nabi = savePrescription(otherFamilyId, syrup, "나비");
        var missed = DoseFixture.saveDose(doseRepository, kongi, DATE.atTime(8, 0)).getId();
        var due = doseRepository.saveAndFlush(
            DoseFixture.dose()
                .prescriptionId(nabi)
                .scheduledAt(DATE.atTime(9, 1))
                .amount(new BigDecimal("0.5"))
                .create()
        ).getId();
        DoseFixture.saveDose(doseRepository, kongi, DATE.atTime(8, 1));
        DoseFixture.saveDose(doseRepository, kongi, DATE.atTime(9, 0));

        var doses = doseReader.findToRemind(DATE.atTime(9, 1, 20));

        assertThat(doses)
            .extracting(
                DoseToRemind::doseId,
                DoseToRemind::familyId,
                DoseToRemind::scheduledAt,
                DoseToRemind::progressStatus,
                DoseToRemind::petName,
                DoseToRemind::medicineName,
                DoseToRemind::amount,
                DoseToRemind::unit
            )
            .containsExactly(
                tuple(
                    missed,
                    familyId,
                    DATE.atTime(8, 0),
                    DoseProgressStatus.MISSED,
                    "콩이",
                    "넥스가드",
                    new BigDecimal("1.0"),
                    "정"
                ),
                tuple(
                    due,
                    otherFamilyId,
                    DATE.atTime(9, 1),
                    DoseProgressStatus.PENDING,
                    "나비",
                    "기침약",
                    new BigDecimal("0.5"),
                    "ml"
                )
            );
    }

    @Covers({"195:AC-3", "195:AC-8", "195:AC-9", "R-NOTI-2"})
    @ParameterizedTest
    @EnumSource(DoseRecordType.class)
    void 먹였거나_건너뛴_복용은_예정_시각과_놓침이_되는_때에_알릴_복용에_없고_기록이_없거나_취소한_복용만_있다(DoseRecordType type) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var recorderId = MemberFixture.saveMember(memberRepository).getId();
        var recorded = DoseFixture.saveDose(
            doseRepository,
            savePrescription(familyId, medicineId, "보리"),
            DATE.atTime(8, 0)
        );
        var canceled = DoseFixture.saveDose(
            doseRepository,
            savePrescription(familyId, medicineId, "나비"),
            DATE.atTime(8, 0)
        );
        var notRecorded = DoseFixture.saveDose(
            doseRepository,
            savePrescription(familyId, medicineId, "콩이"),
            DATE.atTime(8, 0)
        );
        doseRecordRepository.saveAndFlush(recorded.record(recorderId, type, null, DATE.atTime(7, 30)));
        var canceledRecord = canceled.record(recorderId, type, null, DATE.atTime(7, 30));
        canceled.cancelRecord(canceledRecord, recorderId, DATE.atTime(7, 40));
        doseRecordRepository.saveAndFlush(canceledRecord);

        var due = doseReader.findToRemind(DATE.atTime(8, 0));
        var missed = doseReader.findToRemind(DATE.atTime(9, 1));

        assertThat(due).extracting(DoseToRemind::doseId)
            .containsExactly(canceled.getId(), notRecorded.getId());
        assertThat(missed).extracting(DoseToRemind::doseId)
            .containsExactly(canceled.getId(), notRecorded.getId());
    }

    @Covers({"195:AC-10", "195:AC-11", "R-NOTI-12"})
    @Test
    void 종료한_처방의_복용은_알릴_복용에_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescription = PrescriptionFixture.prescription()
            .petId(PetFixture.savePet(petRepository, familyId, "보리").getId())
            .medicineId(medicineId)
            .create();
        prescription.end(DATE.atTime(8, 30));
        var prescriptionId = prescriptionRepository.saveAndFlush(prescription).getId();
        DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(8, 0));

        var doses = doseReader.findToRemind(DATE.atTime(9, 1));

        assertThat(doses).isEmpty();
    }

    @Covers("195:AC-12")
    @ParameterizedTest
    @CsvSource({"07:30, 08:00", "08:30, 09:01"})
    void 예정_시각이_되기_전이나_놓침이_되기_전에_별로_보낸_반려동물의_복용은_알릴_복용에_없다(LocalTime sentToStarAt, LocalTime now) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리");
        var boris = PrescriptionFixture.savePrescription(prescriptionRepository, bori.getId(), medicineId).getId();
        var nabis = savePrescription(familyId, medicineId, "나비");
        DoseFixture.saveDose(doseRepository, boris, DATE.atTime(8, 0));
        var nabisDose = DoseFixture.saveDose(doseRepository, nabis, DATE.atTime(8, 0)).getId();

        prescriptionManager.endAllOfPet(new PetSentToStar(bori.getId(), DATE.atTime(sentToStarAt)));

        var doses = doseReader.findToRemind(DATE.atTime(now));
        assertThat(doses).extracting(DoseToRemind::doseId)
            .containsExactly(nabisDose);
    }

    @Test
    void 삭제한_복용이나_삭제한_처방이나_삭제한_가족의_복용은_알릴_복용에_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var deletedDose = DoseFixture.dose()
            .prescriptionId(savePrescription(familyId, medicineId, "보리"))
            .scheduledAt(DATE.atTime(8, 0))
            .create();
        deletedDose.delete(DATE.atTime(7, 0));
        doseRepository.saveAndFlush(deletedDose);
        var deletedPrescription = PrescriptionFixture.prescription()
            .petId(PetFixture.savePet(petRepository, familyId, "나비").getId())
            .medicineId(medicineId)
            .create();
        deletedPrescription.delete(DATE.atTime(7, 0));
        var deletedPrescriptionId = prescriptionRepository.saveAndFlush(deletedPrescription).getId();
        DoseFixture.saveDose(doseRepository, deletedPrescriptionId, DATE.atTime(8, 0));
        var deletedFamily = FamilyFixture.saveFamily(memberRepository, familyRepository);
        var othersMedicineId = MedicineFixture.saveMedicine(medicineRepository, deletedFamily.getId()).getId();
        DoseFixture.saveDose(
            doseRepository,
            savePrescription(deletedFamily.getId(), othersMedicineId, "초코"),
            DATE.atTime(8, 0)
        );
        deletedFamily.delete(DATE.atTime(7, 0));
        familyRepository.saveAndFlush(deletedFamily);

        var doses = doseReader.findToRemind(DATE.atTime(8, 0));

        assertThat(doses).isEmpty();
    }

    @Covers("196:AC-11")
    @Test
    void 잔소리를_보낼_복용을_찾으면_예정_시각과_반려동물의_이름이_있고_종료한_처방의_복용에만_종료했다고_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var active = savePrescription(familyId, medicineId, "콩이");
        var ended = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(PetFixture.savePet(petRepository, familyId, "나비").getId())
                .medicineId(medicineId)
                .ended()
                .create()
        ).getId();
        var activeDose = DoseFixture.saveDose(doseRepository, active, DATE.atTime(8, 0)).getId();
        var endedDose = DoseFixture.saveDose(doseRepository, ended, DATE.atTime(9, 0)).getId();

        assertThat(doseReader.findToNudge(familyId, activeDose))
            .isEqualTo(new DoseToNudge(activeDose, familyId, DATE.atTime(8, 0), "콩이", false, null));
        assertThat(doseReader.findToNudge(familyId, endedDose))
            .isEqualTo(new DoseToNudge(endedDose, familyId, DATE.atTime(9, 0), "나비", true, null));
    }

    @Covers({"196:AC-9", "196:AC-10"})
    @Test
    void 기록이_있는_복용에_잔소리를_보내려고_찾으면_먼저_남긴_기록이_있고_기록을_취소한_복용에는_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = savePrescription(familyId, medicineId, "콩이");
        var skipped = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(8, 0));
        var canceled = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(20, 0));
        var recorder = MemberFixture.saveMember(memberRepository);
        var first = DoseFixture.saveSkip(doseRecordRepository, skipped, recorder.getId(), "병원에서 먹이지 말라고 함");
        var record = DoseFixture.saveRecord(doseRecordRepository, canceled, recorder.getId());
        canceled.cancelRecord(record, recorder.getId(), DATE.atTime(20, 5));
        doseRecordRepository.saveAndFlush(record);

        assertThat(doseReader.findToNudge(familyId, skipped.getId()).record())
            .isEqualTo(DoseRecordSummary.of(first, recorder));
        assertThat(doseReader.findToNudge(familyId, canceled.getId()).record()).isNull();
    }

    @Covers("196:AC-12")
    @Test
    void 별로_보낸_반려동물의_복용이나_삭제한_복용이나_삭제한_처방의_복용이나_다른_가족의_복용에_잔소리를_보내려고_찾으면_리소스를_찾을_수_없다고_거절한다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var inStar = petRepository.saveAndFlush(
            PetFixture.pet()
                .familyId(familyId)
                .name("콩이")
                .inStar()
                .create()
        ).getId();
        var inStarsPrescription = PrescriptionFixture.savePrescription(prescriptionRepository, inStar, medicineId)
            .getId();
        var inStarsDose = DoseFixture.saveDose(doseRepository, inStarsPrescription, DATE.atTime(8, 0)).getId();
        var deletedDose = DoseFixture.dose()
            .prescriptionId(savePrescription(familyId, medicineId, "보리"))
            .create();
        deletedDose.delete(DATE.atTime(9, 0));
        var deletedDoseId = doseRepository.saveAndFlush(deletedDose).getId();
        var deletedPrescription = PrescriptionFixture.prescription()
            .petId(PetFixture.savePet(petRepository, familyId, "나비").getId())
            .medicineId(medicineId)
            .create();
        deletedPrescription.delete(DATE.atTime(9, 0));
        var deletedPrescriptionId = prescriptionRepository.saveAndFlush(deletedPrescription).getId();
        var doseOfDeletedPrescription = DoseFixture.saveDose(doseRepository, deletedPrescriptionId, DATE.atTime(8, 0))
            .getId();
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var othersMedicineId = MedicineFixture.saveMedicine(medicineRepository, otherFamilyId).getId();
        var othersPrescriptionId = savePrescription(otherFamilyId, othersMedicineId, "초코");
        var othersDose = DoseFixture.saveDose(doseRepository, othersPrescriptionId, DATE.atTime(8, 0)).getId();

        for (Long doseId : List.of(inStarsDose, deletedDoseId, doseOfDeletedPrescription, othersDose)) {
            assertRejected(() -> doseReader.findToNudge(familyId, doseId), ErrorCode.DEFAULT_NOT_FOUND);
        }
    }

    /** 복용은 저장한 처방을 가리켜야 한다. CI의 PostgreSQL에는 복용에서 처방으로 가는 외래 키가 있다. */
    private Long savePrescription(Long familyId, Long medicineId, String petName) {
        var petId = PetFixture.savePet(petRepository, familyId, petName).getId();

        return PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
    }

}
