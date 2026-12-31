package com.yakmeogeotgae.medication.dto.request;

import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.dto.command.NewDoseRecord;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record DoseRecordCreateRequest(
    @NotNull(message = "type은 필수입니다.")
    @Schema(description = "기록의 종류. 먹임(GIVEN)만 받는다", example = "GIVEN")
    GivenType type
) {

    public NewDoseRecord toNewDoseRecord() {
        return NewDoseRecord.of(DoseRecordType.GIVEN, null);
    }

    /** 건너뛰기는 다른 경로라, 도메인의 기록 종류 중 먹임만 받는다. */
    public enum GivenType {
        GIVEN
    }

}
