package com.yakmeogeotgae.notification.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.implement.DoseReminderNotifier;
import com.yakmeogeotgae.notification.implement.DoseReminderTracker;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.AsyncTasks;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

/** 스케줄 작업은 테스트에서 꺼져 있어, 실행할 시각은 계산해 확인하고 하는 일은 직접 불러 확인한다. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
@RequiredArgsConstructor
class DoseReminderSchedulerTest {

    private final DoseReminderNotifier doseReminderNotifier;
    private final AsyncTasks asyncTasks;
    private final DoseRepository doseRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final PetRepository petRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers("195:AC-4")
    @Test
    void 자정이_지나면_오늘의_복용을_만든_뒤_0시_0분_안에_알릴_복용을_찾고_그_뒤로_1분마다_찾는다() throws Exception {
        var midnight = LocalDateTime.of(2026, 12, 17, 0, 0);
        var beforeMidnight = midnight.minusSeconds(1);
        var doseScheduler = Class.forName("com.yakmeogeotgae.medication.presentation.DoseScheduler");
        var reminderCron = cronOf(DoseReminderScheduler.class);

        var dosesScheduledAt = cronOf(doseScheduler).next(beforeMidnight);
        var first = reminderCron.next(beforeMidnight);
        var second = reminderCron.next(first);

        assertThat(first).isAfter(dosesScheduledAt);
        assertThat(first.truncatedTo(ChronoUnit.MINUTES)).isEqualTo(midnight);
        assertThat(second).isEqualTo(first.plusMinutes(1));
    }

    @Test
    void 보낼_알림이_있으면_건수를_로그에_남기고_없으면_남기지_않는다(CapturedOutput output) {
        newScheduler().notifyReminders();
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var petId = PetFixture.savePet(petRepository, familyId, "보리").getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        // 저장하는 사이에 분이 바뀌어도 알릴 복용이 하나가 되게, 다음 분의 복용도 둔다.
        var thisMinute = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        DoseFixture.saveDose(doseRepository, prescriptionId, thisMinute);
        DoseFixture.saveDose(doseRepository, prescriptionId, thisMinute.plusMinutes(1));

        newScheduler().notifyReminders();

        asyncTasks.awaitAll();
        assertThat(output.getOut().lines())
            .filteredOn(line -> line.contains("[DoseReminderScheduler]"))
            .singleElement(STRING)
            .endsWith("count=1");
    }

    /** 한 번 확인한 분은 다시 확인하지 않아, 같은 분에 두 번 부르려면 새로 만든다. */
    private DoseReminderScheduler newScheduler() {
        return new DoseReminderScheduler(new DoseReminderTracker(doseReminderNotifier));
    }

    private static CronExpression cronOf(Class<?> scheduler) {
        return Stream.of(scheduler.getDeclaredMethods())
            .flatMap(method -> Stream.of(method.getAnnotationsByType(Scheduled.class)))
            .map(Scheduled::cron)
            .filter(cron -> !cron.isEmpty())
            .map(CronExpression::parse)
            .findFirst()
            .orElseThrow();
    }

}
