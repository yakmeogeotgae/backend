package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.implement.PrescriptionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 처방에 대해 정해진 때 실행하는 작업의 시작점. */
@Component
@RequiredArgsConstructor
class PrescriptionScheduler {

    private final PrescriptionManager prescriptionManager;

    @Scheduled(cron = "${medication.prescription.auto-end-cron:0 * * * * *}")
    void endPastEndDate() {
        prescriptionManager.endAllPastEndDate();
    }

}
