package com.yakmeogeotgae.medication.dto.request;

import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.dto.command.NewDoseRecord;
import io.swagger.v3.oas.annotations.media.Schema;

public record DoseSkipRequest(
    @Schema(description = "건너뛴 사유. 선택이고 200자 이하다", example = "병원에서 저녁 약은 먹이지 말라고 함")
    String reason
) {

    public NewDoseRecord toNewDoseRecord() {
        return NewDoseRecord.of(DoseRecordType.SKIPPED, reason);
    }

}
