package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.implement.DoseManager;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 복용에 대해 정해진 때 실행하는 작업의 시작점. */
@Component
@RequiredArgsConstructor
class DoseScheduler {

    private final DoseManager doseManager;

    @Scheduled(cron = "10 0 0 * * *") // 매일 0시 0분 10초. 0시보다 일찍 실행되면 전날을 오늘로 읽는다
    void scheduleToday() {
        doseManager.scheduleToday();
    }

}
