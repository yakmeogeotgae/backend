package com.yakmeogeotgae.medication.domain;

/** 기록이 없는 복용의 상태. 먹임과 건너뜀은 기록이 생긴 뒤에 더한다. */
public enum DoseProgressStatus {
    PENDING,
    MISSED
}
