package com.yakmeogeotgae.medication.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
@RequiredArgsConstructor
class PrescriptionSchedulerTest {

    private final PrescriptionScheduler prescriptionScheduler;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Test
    void 기간이_지난_처방을_종료하면_종료한_건수를_로그에_남긴다(CapturedOutput output) {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var yesterday = LocalDate.now().minusDays(1);
        prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(medicineId)
                .startDate(yesterday)
                .endDate(yesterday)
                .create()
        );

        prescriptionScheduler.endPastEndDate();

        assertThat(output.getOut().lines())
            .filteredOn(line -> line.contains("[PrescriptionScheduler]"))
            .singleElement(STRING)
            .endsWith("count=1");
    }

}
