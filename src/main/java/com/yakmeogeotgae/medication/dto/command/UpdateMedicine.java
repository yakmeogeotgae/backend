package com.yakmeogeotgae.medication.dto.command;

import com.yakmeogeotgae.medication.domain.DoseUnit;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record UpdateMedicine(
    Long medicineId,
    String name,
    DoseUnit unit,
    String memo
) {

    public static UpdateMedicine of(Long medicineId, String name, DoseUnit unit, String memo) {
        return UpdateMedicine.builder()
            .medicineId(medicineId)
            .name(name)
            .unit(unit)
            .memo(memo)
            .build();
    }

}
