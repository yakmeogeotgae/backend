package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.implement.PrescriptionCleaner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
class PrescriptionScheduler {

    private final PrescriptionCleaner prescriptionCleaner;

    @Scheduled(cron = "0 0 * * * *")
    void endPastEndDate() {
        int count = prescriptionCleaner.endAllPastEndDate();

        log.info("[PrescriptionScheduler] 기간이 지난 처방 종료 - count={}", count);
    }

}
