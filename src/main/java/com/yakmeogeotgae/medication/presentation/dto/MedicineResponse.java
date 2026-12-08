package com.yakmeogeotgae.medication.presentation.dto;

import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.Medicine;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record MedicineResponse(
    @Schema(description = "약 id", example = "1")
    String id,

    @Schema(description = "약 이름", example = "아포퀠 5.4mg")
    String name,

    @Schema(description = "용량 단위", example = "TABLET")
    DoseUnit unit,

    @Schema(description = "메모. 없으면 내보내지 않는다", example = "밥 먹고 먹이기")
    String memo
) {

    public static MedicineResponse from(Medicine medicine) {
        return MedicineResponse.builder()
            .id(medicine.getId().toString())
            .name(medicine.getName().value())
            .unit(medicine.getUnit())
            .memo(medicine.getMemo())
            .build();
    }

}
