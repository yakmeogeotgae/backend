package com.yakmeogeotgae.medication.presentation.dto;

import com.yakmeogeotgae.medication.input.FindDose;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record DoseFindRequest(
    @Schema(description = "고른 반려동물의 id. 없으면 가족과 함께 있는 모든 반려동물이다", example = "7")
    Long petId,

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Schema(description = "볼 날짜. YYYY-MM-DD 형식이다. 없으면 오늘이다", example = "2026-12-14")
    LocalDate date
) {

    public FindDose toFindDose() {
        return FindDose.of(petId, date);
    }

}
