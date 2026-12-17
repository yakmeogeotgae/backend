package com.yakmeogeotgae.medication.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@IntegrationTest
@RequiredArgsConstructor
class DoseRecordReaderTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 14);

    private final DoseRecordReader doseRecordReader;
    private final DoseRepository doseRepository;
    private final DoseRecordRepository doseRecordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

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
            assertRejected(() -> doseRecordReader.find(doseId), ErrorCode.DEFAULT_NOT_FOUND);
        }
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

        var recordTypes = doseRecordReader.findTypes(List.of(given, skipped, notRecorded));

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

        var exists = doseRecordReader.existsByPrescriptions(List.of(bori, nabi));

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

        var exists = doseRecordReader.existsByPrescriptions(List.of(bori));

        assertThat(exists).isFalse();
    }

    /** 복용은 저장한 처방을 가리켜야 한다. CI의 PostgreSQL에는 복용에서 처방으로 가는 외래 키가 있다. */
    private Long savePrescription(Long familyId, Long medicineId, String petName) {
        var petId = PetFixture.savePet(petRepository, familyId, petName).getId();

        return PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
    }

}
