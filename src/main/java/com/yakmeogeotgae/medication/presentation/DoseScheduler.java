package com.yakmeogeotgae.medication.presentation;

import com.yakmeogeotgae.medication.implement.DoseManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;

@Slf4j
@Component
@RequiredArgsConstructor
class DoseScheduler {

    private final DoseManager doseManager;

    @Scheduled(cron = "10 0 0 * * *") // 0시보다 일찍 실행되면 전날을 오늘로 읽는다. 그래서 0시가 아니라 10초 뒤에 실행한다.
    @Scheduled(initialDelay = 0) // 0시에 서버가 멈춰 있었으면 오늘의 복용이 없다. 그래서 서버가 켜질 때도 한 번 실행한다.
    void scheduleToday() {
        int count = scheduleOrRetry();

        log.info("[DoseScheduler] 오늘의 복용 생성 - count={}", count);
    }

    /**
     * DB의 연결, 잠금, 쿼리를 상한까지 기다리면 이 작업이 실패한다. 가족 삭제와 처방을 잠그는 순서가 엇갈려도 DB가 끊는다. 다음 실행은 내일이라 바로 한 번 더 실행한다.
     */
    private int scheduleOrRetry() {
        try {
            return doseManager.scheduleToday();
        } catch (PessimisticLockingFailureException | QueryTimeoutException | CannotCreateTransactionException e) {
            log.warn("[DoseScheduler] 오늘의 복용 생성 다시 실행 - reason={}", e.getClass().getSimpleName());

            return doseManager.scheduleToday();
        }
    }

}
