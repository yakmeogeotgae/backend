package com.yakmeogeotgae.medication.presentation.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.yakmeogeotgae.medication.application.dto.PrescriptionDetail;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.domain.RepeatType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record PrescriptionResponse(
    @Schema(description = "처방 id", example = "10")
    String id,

    @Schema(description = "반려동물 id", example = "7")
    String petId,

    @Schema(description = "약 id", example = "3")
    String medicineId,

    @Schema(description = "약 이름", example = "아포퀠 5.4mg")
    String medicineName,

    @Schema(description = "약의 단위. 복용 시각의 양의 단위다", example = "TABLET")
    DoseUnit unit,

    @Schema(description = "처방의 상태. 진행 중이면 ACTIVE, 종료했으면 ENDED다", example = "ACTIVE")
    PrescriptionProgressStatus progressStatus,

    @Schema(description = "반복 방식", example = "WEEKDAYS")
    RepeatType repeatType,

    @Schema(description = "요일 지정의 요일. 월요일부터 있다. WEEKDAYS가 아니면 내보내지 않는다", example = "[\"MONDAY\", \"THURSDAY\"]")
    List<DayOfWeek> weekdays,

    @Schema(description = "며칠마다의 날수. EVERY_N_DAYS가 아니면 내보내지 않는다", example = "3")
    Integer intervalDays,

    @Schema(description = "며칠마다의 기준일. 이 날부터 날수를 센다. EVERY_N_DAYS가 아니면 내보내지 않는다", example = "2026-12-15")
    LocalDate intervalStartDate,

    @Schema(description = "매달 같은 날의 날짜. MONTHLY가 아니면 내보내지 않는다", example = "15")
    Integer dayOfMonth,

    @Schema(description = "하루의 복용 시각과 그 시각의 양. 이른 시각부터 있다", example = "[{\"time\": \"08:00\", \"amount\": 1.0}, {\"time\": \"20:00\", \"amount\": 0.5}]")
    List<DoseTimeResponse> doseTimes,

    @Schema(description = "시작일", example = "2026-12-08")
    LocalDate startDate,

    @Schema(description = "끝나는 날. 없으면 내보내지 않는다", example = "2026-12-31")
    LocalDate endDate
) {

    public static PrescriptionResponse from(PrescriptionDetail prescriptionDetail) {
        Prescription prescription = prescriptionDetail.prescription();
        Medicine medicine = prescriptionDetail.medicine();
        RepeatRule repeatRule = prescription.getRepeatRule();

        return PrescriptionResponse.builder()
            .id(prescription.getId().toString())
            .petId(prescription.getPetId().toString())
            .medicineId(prescription.getMedicineId().toString())
            .medicineName(medicine.getName().value())
            .unit(medicine.getUnit())
            .progressStatus(prescription.getProgressStatus())
            .repeatType(repeatRule.repeatType())
            .weekdays(repeatRule.weekdays())
            .intervalDays(repeatRule.intervalDays())
            .intervalStartDate(repeatRule.intervalStartDate())
            .dayOfMonth(repeatRule.dayOfMonth())
            .doseTimes(
                prescriptionDetail.doseTimes()
                    .stream()
                    .map(DoseTimeResponse::from)
                    .toList()
            )
            .startDate(prescription.getStartDate())
            .endDate(prescription.getEndDate())
            .build();
    }

    @Builder(access = AccessLevel.PRIVATE)
    public record DoseTimeResponse(
        @JsonFormat(pattern = "HH:mm")
        @Schema(description = "복용 시각. HH:mm 형식이다", type = "string", example = "08:00")
        LocalTime time,

        @Schema(description = "그 시각의 양. 단위는 약의 단위다", example = "1.0")
        BigDecimal amount
    ) {

        public static DoseTimeResponse from(DoseTime doseTime) {
            return DoseTimeResponse.builder()
                .time(doseTime.time())
                .amount(doseTime.amount())
                .build();
        }

    }

}
