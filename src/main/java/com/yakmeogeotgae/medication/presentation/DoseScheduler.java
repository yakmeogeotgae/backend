package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.implement.DoseManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
class DoseScheduler {

    private final DoseManager doseManager;

    @Scheduled(cron = "10 0 0 * * *") // 0시보다 일찍 실행되면 전날을 오늘로 읽는다. 그래서 0시가 아니라 10초 뒤에 실행한다.
    @Scheduled(initialDelay = 0) // 0시에 서버가 멈춰 있었으면 오늘의 복용이 없다. 그래서 서버가 켜질 때도 한 번 실행한다.
    void scheduleToday() {
        int count = doseManager.scheduleToday();

        log.info("[DoseScheduler] 오늘의 복용 생성 - count={}", count);
    }

}
