package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.implement.PrescriptionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class PrescriptionScheduler {

    private final PrescriptionManager prescriptionManager;

    @Scheduled(cron = "0 0 * * * *")
    void endPastEndDate() {
        prescriptionManager.endAllPastEndDate();
    }

}
