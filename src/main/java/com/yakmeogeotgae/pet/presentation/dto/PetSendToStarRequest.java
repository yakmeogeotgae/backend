package com.yakmeogeotgae.pet.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record PetSendToStarRequest(
    @NotNull(message = "petId는 필수입니다.")
    @Schema(description = "별로 보낼 반려동물의 ID", type = "string", example = "1")
    Long petId
) {
}
