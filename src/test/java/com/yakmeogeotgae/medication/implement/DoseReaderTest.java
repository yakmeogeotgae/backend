package com.yakmeogeotgae.medication.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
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
class DoseReaderTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 14);

    private final DoseReader doseReader;
    private final DoseRepository doseRepository;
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
        var prescriptionId = savePrescription(familyId, medicineId, "보리");
        var midnight = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atStartOfDay());
        var lastMinute = DoseFixture.saveDose(doseRepository, prescriptionId, DATE.atTime(23, 59));
        DoseFixture.saveDose(doseRepository, prescriptionId, DATE.minusDays(1).atTime(23, 59));
        DoseFixture.saveDose(doseRepository, prescriptionId, DATE.plusDays(1).atStartOfDay());

        var doses = doseReader.findScheduledOn(List.of(prescriptionId), DATE);

        assertThat(doses).extracting(Dose::getId)
            .containsExactlyInAnyOrder(midnight.getId(), lastMinute.getId());
    }

    @Covers("163:AC-1")
    @Test
    void 처방_여럿의_그날_복용을_찾으면_예정_시각이_이른_것부터_같은_시각은_먼저_만든_것부터_있고_다른_처방의_복용은_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var bori = savePrescription(familyId, medicineId, "보리");
        var nabi = savePrescription(familyId, medicineId, "나비");
        var choco = savePrescription(familyId, medicineId, "초코");
        var evening = DoseFixture.saveDose(doseRepository, bori, DATE.atTime(20, 0));
        var morning = DoseFixture.saveDose(doseRepository, nabi, DATE.atTime(8, 0));
        var sameMorning = DoseFixture.saveDose(doseRepository, bori, DATE.atTime(8, 0));
        DoseFixture.saveDose(doseRepository, choco, DATE.atTime(7, 0));

        var doses = doseReader.findScheduledOn(List.of(bori, nabi), DATE);

        assertThat(doses).extracting(Dose::getId)
            .containsExactly(morning.getId(), sameMorning.getId(), evening.getId());
    }

    /** 복용은 저장한 처방을 가리켜야 한다. CI의 PostgreSQL에는 복용에서 처방으로 가는 외래 키가 있다. */
    private Long savePrescription(Long familyId, Long medicineId, String petName) {
        var petId = PetFixture.savePet(petRepository, familyId, petName).getId();

        return PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
    }

}
