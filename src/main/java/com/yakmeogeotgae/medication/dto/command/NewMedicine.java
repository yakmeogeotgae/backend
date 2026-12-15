package com.yakmeogeotgae.medication.dto.command;

import com.yakmeogeotgae.medication.domain.DoseUnit;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewMedicine(
    String name,
    DoseUnit unit,
    String memo
) {

    public static NewMedicine of(String name, DoseUnit unit, String memo) {
        return NewMedicine.builder()
            .name(name)
            .unit(unit)
            .memo(memo)
            .build();
    }

}
