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
import com.yakmeogeotgae.shared.Covers;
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

        var details = doseDetailReader.findOn(List.of(bori), DATE, DATE.atTime(12, 0));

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

        var details = doseDetailReader.findOn(List.of(bori), DATE, DATE.atTime(12, 0));

        assertThat(details).extracting(detail -> detail.dose().getId())
            .containsExactly(endedDose);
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

        var details = doseDetailReader.findOn(List.of(bori), DATE, DATE.atTime(23, 30));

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

}
