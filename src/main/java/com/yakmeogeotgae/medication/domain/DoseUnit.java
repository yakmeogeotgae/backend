package com.yakmeogeotgae.medication.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DoseUnit {

    TABLET("정"),
    ML("ml"),
    MG("mg"),
    PACKET("포"),
    CAPSULE("캡슐"),
    DROP("방울"),
    PIECE("개"),
    SPOON("스푼"),
    TIMES("회");

    private final String label;

}
