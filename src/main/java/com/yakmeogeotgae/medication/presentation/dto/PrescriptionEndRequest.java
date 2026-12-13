package com.yakmeogeotgae.medication.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record PrescriptionEndRequest(
    @NotNull(message = "prescriptionId는 필수입니다.")
    @Schema(description = "종료할 처방의 ID", type = "string", example = "10")
    Long prescriptionId
) {
}
