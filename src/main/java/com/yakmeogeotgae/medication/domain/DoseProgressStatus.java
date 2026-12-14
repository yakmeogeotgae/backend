package com.yakmeogeotgae.medication.domain;

/** 기록이 있으면 먹임이고, 기록이 없으면 예정 시각에서 지난 시간이 정한다. */
public enum DoseProgressStatus {
    PENDING,
    GIVEN,
    MISSED
}
