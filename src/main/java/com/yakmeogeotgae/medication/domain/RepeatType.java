package com.yakmeogeotgae.medication.domain;

/** 반복 일정의 방식(RX-11). */
public enum RepeatType {

    /** 매일 */
    DAILY,
    /** 요일 지정 */
    WEEKDAYS,
    /** 며칠마다. 시작일부터 센다 */
    EVERY_N_DAYS,
    /** 매달 같은 날 */
    MONTHLY

}
