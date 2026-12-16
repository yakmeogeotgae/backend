package com.yakmeogeotgae.notification.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

/** 스케줄 작업은 테스트에서 꺼져 있어, 실행하지 않고 실행할 시각을 계산해 확인한다. */
class DoseReminderSchedulerTest {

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

    private static CronExpression cronOf(Class<?> scheduler) {
        return Stream.of(scheduler.getDeclaredMethods())
            .filter(method -> method.isAnnotationPresent(Scheduled.class))
            .map(method -> CronExpression.parse(method.getAnnotation(Scheduled.class).cron()))
            .findFirst()
            .orElseThrow();
    }

}
