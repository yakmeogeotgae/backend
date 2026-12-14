package com.yakmeogeotgae.medication.input;

import com.yakmeogeotgae.medication.domain.DoseRecordType;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewDoseRecord(
    DoseRecordType type
) {

    public static NewDoseRecord from(DoseRecordType type) {
        return NewDoseRecord.builder()
            .type(type)
            .build();
    }

}
