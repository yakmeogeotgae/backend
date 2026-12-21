package com.yakmeogeotgae.notification.presentation;

import com.yakmeogeotgae.notification.implement.DoseReminderNotifier;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
class DoseReminderScheduler {

    private final DoseReminderNotifier doseReminderNotifier;

    @Scheduled(cron = "20 * * * * *") // 오늘의 복용은 0시 0분 10초에 생긴다. 그보다 일찍 실행되면 0시의 복용을 찾지 못한다.
    void notifyReminders() {
        int count = doseReminderNotifier.notifyReminders(LocalDateTime.now());

        // 1분마다 실행해, 보낼 것이 없을 때도 남기면 하루에 1440줄이 쌓인다.
        if (count > 0) {
            log.info("[DoseReminderScheduler] 복용 알림 보내기 - count={}", count);
        }
    }

}
