package com.yakmeogeotgae.medication.presentation.dto;

import com.yakmeogeotgae.medication.application.dto.DoseDetail;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record DoseResponse(
    @Schema(description = "복용 id", example = "101")
    Long id,

    @Schema(description = "반려동물 id", example = "7")
    Long petId,

    @Schema(description = "반려동물 이름", example = "보리")
    String petName,

    @Schema(description = "반려동물 아이콘", example = "ICON_1")
    PetIcon petIcon,

    @Schema(description = "약 id", example = "3")
    Long medicineId,

    @Schema(description = "약 이름", example = "아포퀠 5.4mg")
    String medicineName,

    @Schema(description = "약의 단위. 양의 단위다", example = "TABLET")
    DoseUnit unit,

    @Schema(description = "먹일 양. 복용을 만든 때의 처방의 양이다", example = "1.0")
    BigDecimal amount,

    @Schema(description = "예정 시각", example = "2026-12-14T08:00:00")
    LocalDateTime scheduledAt,

    @Schema(description = "복용의 상태. 먹임을 기록했으면 GIVEN이고, 건너뛰었으면 SKIPPED다. 기록이 없으면 예정 시각에서 1시간 0분까지 PENDING, 1시간 1분부터 MISSED다", example = "GIVEN")
    DoseProgressStatus progressStatus,

    @Schema(description = "복용의 기록. 기록이 없으면 없다")
    DoseRecordResponse record
) {

    public static DoseResponse from(DoseDetail doseDetail) {
        Dose dose = doseDetail.dose();
        Pet pet = doseDetail.pet();
        Medicine medicine = doseDetail.medicine();
        DoseRecordResponse record = doseDetail.record() == null
            ? null
            : DoseRecordResponse.from(doseDetail.record());

        return DoseResponse.builder()
            .id(dose.getId())
            .petId(pet.getId())
            .petName(pet.getName().value())
            .petIcon(pet.getIcon())
            .medicineId(medicine.getId())
            .medicineName(medicine.getName().value())
            .unit(medicine.getUnit())
            .amount(dose.getAmount())
            .scheduledAt(dose.getScheduledAt())
            .progressStatus(doseDetail.progressStatus())
            .record(record)
            .build();
    }

}
