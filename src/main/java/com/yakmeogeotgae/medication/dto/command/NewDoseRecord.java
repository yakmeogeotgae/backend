package com.yakmeogeotgae.medication.dto.command;

import com.yakmeogeotgae.medication.domain.DoseRecordType;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewDoseRecord(
    DoseRecordType type,
    String reason
) {

    public static NewDoseRecord of(DoseRecordType type, String reason) {
        return NewDoseRecord.builder()
            .type(type)
            .reason(reason)
            .build();
    }

}
