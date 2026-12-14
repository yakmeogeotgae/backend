package com.yakmeogeotgae.medication.presentation.dto;

import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.input.NewDoseRecord;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record DoseRecordCreateRequest(
    @NotNull(message = "type은 필수입니다.")
    @Schema(description = "기록의 종류. 먹임(GIVEN)만 받는다", example = "GIVEN")
    DoseRecordType type
) {

    public NewDoseRecord toNewDoseRecord() {
        return NewDoseRecord.from(type);
    }

}
