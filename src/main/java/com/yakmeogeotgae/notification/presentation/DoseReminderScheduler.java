package com.yakmeogeotgae.notification.presentation;

import com.yakmeogeotgae.notification.implement.DoseReminderNotifier;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class DoseReminderScheduler {

    private final DoseReminderNotifier doseReminderNotifier;

    @Scheduled(cron = "20 * * * * *") // 오늘의 복용은 0시 0분 10초에 생긴다. 그보다 일찍 실행되면 0시의 복용을 찾지 못한다.
    void notifyReminders() {
        doseReminderNotifier.notifyReminders(LocalDateTime.now());
    }

}
