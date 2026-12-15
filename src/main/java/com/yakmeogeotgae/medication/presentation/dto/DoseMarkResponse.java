package com.yakmeogeotgae.medication.presentation.dto;

import com.yakmeogeotgae.medication.application.dto.DailyDoseMark;
import com.yakmeogeotgae.medication.domain.DoseMark;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record DoseMarkResponse(
    @Schema(description = "날짜", example = "2026-12-01")
    LocalDate date,

    @Schema(description = "그날의 표시. 놓침이 하나라도 있으면 MISSED, 모두 먹였거나 건너뛰었으면 COMPLETED다", example = "COMPLETED")
    DoseMark mark
) {

    public static DoseMarkResponse from(DailyDoseMark dailyDoseMark) {
        return DoseMarkResponse.builder()
            .date(dailyDoseMark.date())
            .mark(dailyDoseMark.mark())
            .build();
    }

}
