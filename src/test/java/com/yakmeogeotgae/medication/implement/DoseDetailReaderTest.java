package com.yakmeogeotgae.medication.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.dto.result.DoseDetail;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary.Recorder;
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
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class DoseDetailReaderTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 14);

    private final DoseDetailReader doseDetailReader;
    private final DoseRepository doseRepository;
    private final DoseRecordRepository doseRecordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Test
    void 반려동물들의_그날_복용을_찾으면_종료한_처방의_것까지_그날의_삭제하지_않은_복용만_각자의_반려동물과_처방과_약을_가지고_이른_것부터_있다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var apoquel = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var heart = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리");
        var nabi = PetFixture.savePet(petRepository, familyId, "나비");
        var choco = PetFixture.savePet(petRepository, familyId, "초코");
        var boris = PrescriptionFixture.savePrescription(prescriptionRepository, bori.getId(), apoquel).getId();
        var nabisEnded = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(nabi.getId())
                .medicineId(heart)
                .ended()
                .create()
        ).getId();
        var chocos = PrescriptionFixture.savePrescription(prescriptionRepository, choco.getId(), apoquel).getId();
        var deletedPrescription = PrescriptionFixture.prescription()
            .petId(bori.getId())
            .medicineId(heart)
            .create();
        deletedPrescription.delete(DATE.atTime(9, 0));
        var deletedPrescriptionId = prescriptionRepository.saveAndFlush(deletedPrescription).getId();
        var lastMinute = DoseFixture.saveDose(doseRepository, boris, DATE.atTime(23, 59)).getId();
        var nabisMidnight = DoseFixture.saveDose(doseRepository, nabisEnded, DATE.atStartOfDay()).getId();
        var borisMidnight = DoseFixture.saveDose(doseRepository, boris, DATE.atStartOfDay()).getId();
        DoseFixture.saveDose(doseRepository, boris, DATE.minusDays(1).atTime(23, 59));
        DoseFixture.saveDose(doseRepository, boris, DATE.plusDays(1).atStartOfDay());
        DoseFixture.saveDose(doseRepository, chocos, DATE.atTime(7, 0));
        DoseFixture.saveDose(doseRepository, deletedPrescriptionId, DATE.atTime(8, 0));
        var deletedDose = DoseFixture.dose()
            .prescriptionId(boris)
            .scheduledAt(DATE.atTime(12, 0))
            .create();
        deletedDose.delete(DATE.atTime(9, 0));
        doseRepository.saveAndFlush(deletedDose);

        var details = doseDetailReader.findOn(List.of(bori, nabi), DATE, DATE.atTime(12, 0));

        assertThat(details)
            .extracting(
                detail -> detail.dose().getId(),
                detail -> detail.pet().getId(),
                detail -> detail.prescription().getId(),
                detail -> detail.medicine().getId(),
                DoseDetail::progressStatus
            )
            .containsExactly(
                tuple(nabisMidnight, nabi.getId(), nabisEnded, heart, DoseProgressStatus.MISSED),
                tuple(borisMidnight, bori.getId(), boris, apoquel, DoseProgressStatus.MISSED),
                tuple(lastMinute, bori.getId(), boris, apoquel, DoseProgressStatus.PENDING)
            );
    }

    @Test
    void 그날의_복용을_찾으면_취소하지_않은_기록만_상태에_반영돼_있고_누른_사람은_지금의_프로필이거나_id_없는_탈퇴한_회원이다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = PetFixture.savePet(petRepository, familyId, "보리");
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, bori.getId(), medicineId)
            .getId();
        var given = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(8, 0));
        var skipped = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(12, 0));
        var canceled = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(20, 0));
        var notRecorded = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(23, 0));
        var renamed = MemberFixture.saveMember(memberRepository);
        var withdrawn = MemberFixture.saveMember(memberRepository);
        DoseFixture.saveRecord(doseRecordRepository, given, withdrawn.getId());
        DoseFixture.saveSkip(doseRecordRepository, skipped, renamed.getId(), "병원에서 먹이지 말라고 함");
        var canceledRecord = DoseFixture.saveRecord(doseRecordRepository, canceled, renamed.getId());
        canceled.cancelRecord(canceledRecord, renamed.getId(), DATE.atTime(20, 5));
        doseRecordRepository.saveAndFlush(canceledRecord);
        renamed.changeNickname(new Nickname("아빠"));
        renamed.changeProfileIcon(ProfileIcon.ICON_2);
        memberRepository.saveAndFlush(renamed);
        withdrawn.withdraw(DATE.atTime(21, 0));
        memberRepository.saveAndFlush(withdrawn);

        var details = doseDetailReader.findOn(List.of(bori), DATE, DATE.atTime(23, 30));

        assertThat(details)
            .extracting(detail -> detail.dose().getId(), DoseDetail::progressStatus, DoseDetail::record)
            .containsExactly(
                tuple(
                    given.getId(),
                    DoseProgressStatus.GIVEN,
                    new DoseRecordSummary(
                        DoseRecordType.GIVEN,
                        new Recorder(null, "탈퇴한 회원", null),
                        DATE.atTime(8, 0),
                        null
                    )
                ),
                tuple(
                    skipped.getId(),
                    DoseProgressStatus.SKIPPED,
                    new DoseRecordSummary(
                        DoseRecordType.SKIPPED,
                        new Recorder(renamed.getId(), "아빠", ProfileIcon.ICON_2),
                        DATE.atTime(12, 0),
                        "병원에서 먹이지 말라고 함"
                    )
                ),
                tuple(canceled.getId(), DoseProgressStatus.MISSED, null),
                tuple(notRecorded.getId(), DoseProgressStatus.PENDING, null)
            );
    }

}
