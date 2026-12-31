package com.yakmeogeotgae.medication.domain;

import java.util.List;
import java.util.Optional;

/** 달력의 날짜 하나에 보이는 표시. */
public enum DoseMark {

    MISSED,
    COMPLETED;

    /** {@code statuses}는 그날의 복용의 상태다. 놓침 없이 아직 먹이지 않음이 남았거나 복용이 없으면 표시가 없다. */
    public static Optional<DoseMark> from(List<DoseProgressStatus> statuses) {
        if (statuses.contains(DoseProgressStatus.MISSED)) {
            return Optional.of(MISSED);
        }

        if (statuses.isEmpty() || statuses.contains(DoseProgressStatus.PENDING)) {
            return Optional.empty();
        }

        return Optional.of(COMPLETED);
    }

}
