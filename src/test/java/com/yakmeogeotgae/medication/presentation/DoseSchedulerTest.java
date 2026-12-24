package com.yakmeogeotgae.medication.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.implement.DoseManager;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.CannotCreateTransactionException;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
@RequiredArgsConstructor
class DoseSchedulerTest {

    private final DoseScheduler doseScheduler;
    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Test
    void 오늘의_복용을_만들면_만든_건수를_만들_것이_없으면_0건을_로그에_남긴다(CapturedOutput output) {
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
        PrescriptionFixture.changeDoseTimesCreatedAt(jdbcTemplate, prescriptionId, LocalDateTime.now().minusDays(1));

        doseScheduler.scheduleToday();
        doseScheduler.scheduleToday();

        assertThat(output.getOut().lines().filter(line -> line.contains("[DoseScheduler]")))
            .satisfiesExactly(
                first -> assertThat(first).endsWith("count=2"),
                second -> assertThat(second).endsWith("count=0")
            );
    }

    @ParameterizedTest
    @MethodSource("databaseFailures")
    void DB를_기다리다_실패하면_바로_한_번_다시_실행한다(RuntimeException failure) {
        var doseManager = mock(DoseManager.class);
        when(doseManager.scheduleToday()).thenThrow(failure)
            .thenReturn(2);

        new DoseScheduler(doseManager).scheduleToday();

        verify(doseManager, times(2)).scheduleToday();
    }

    private static Stream<RuntimeException> databaseFailures() {
        return Stream.of(
            new CannotAcquireLockException("잠금"),
            new QueryTimeoutException("쿼리"),
            new CannotCreateTransactionException("연결")
        );
    }

}
