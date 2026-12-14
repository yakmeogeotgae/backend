package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.implement.DoseManager;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class DoseScheduler {

    private final DoseManager doseManager;

    @Scheduled(cron = "10 0 0 * * *") // 0시보다 일찍 실행되면 전날을 오늘로 읽는다. 그래서 0시가 아니라 10초 뒤에 실행한다.
    void scheduleToday() {
        doseManager.scheduleToday();
    }

}
