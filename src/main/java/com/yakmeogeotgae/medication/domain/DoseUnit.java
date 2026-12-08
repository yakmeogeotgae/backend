package com.yakmeogeotgae.medication.domain;

/** 약의 용량 단위. 정한 단위 중에서 고르고 직접 입력하지 않는다(R-MED-4). */
public enum DoseUnit {

    /** 정 */
    TABLET,
    /** ml */
    ML,
    /** mg */
    MG,
    /** 포 */
    PACKET,
    /** 캡슐 */
    CAPSULE,
    /** 방울 */
    DROP,
    /** 개 */
    PIECE,
    /** 스푼 */
    SPOON,
    /** 회 */
    TIMES

}
