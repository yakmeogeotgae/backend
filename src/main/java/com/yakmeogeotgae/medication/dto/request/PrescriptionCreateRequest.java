package com.yakmeogeotgae.medication.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.dto.command.NewPrescription;
import com.yakmeogeotgae.medication.dto.command.NewPrescription.NewDoseTime;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record PrescriptionCreateRequest(
    @NotNull(message = "medicineId는 필수입니다.")
    @Schema(description = "건 약의 id. 그 가족의 약 목록에 있는 약이다", type = "string", example = "3")
    Long medicineId,

    @NotNull(message = "repeatType은 필수입니다.")
    @Schema(description = "반복 방식. DAILY(매일), WEEKDAYS(요일 지정), EVERY_N_DAYS(며칠마다), MONTHLY(매달 같은 날) 중 하나다", example = "WEEKDAYS")
    RepeatType repeatType,

    @Schema(description = "요일 지정의 요일. WEEKDAYS일 때 하나 이상 보낸다. MONDAY~SUNDAY 중에서 고른다. 같은 요일은 한 번으로 저장한다", example = "[\"MONDAY\", \"THURSDAY\"]")
    List<@NotNull(message = "weekdays의 항목은 비울 수 없습니다.") DayOfWeek> weekdays,

    @Schema(description = "며칠마다의 날수. EVERY_N_DAYS일 때 보낸다. 2 이상의 정수이고 시작일부터 센다", example = "3")
    Integer intervalDays,

    @Schema(description = "매달 같은 날의 날짜. MONTHLY일 때 보낸다. 1~31의 정수다", example = "15")
    Integer dayOfMonth,

    @NotNull(message = "doseTimes는 필수입니다.")
    @Schema(description = "하루의 복용 시각과 그 시각의 양. 하나 이상 10개 이하이고 같은 시각은 한 번만 넣는다", example = "[{\"time\": \"08:00\", \"amount\": 1}, {\"time\": \"20:00\", \"amount\": 0.5}]")
    List<@NotNull(message = "doseTimes의 항목은 비울 수 없습니다.") @Valid DoseTime> doseTimes,

    @NotNull(message = "startDate는 필수입니다.")
    @Schema(description = "시작일. 오늘이나 그 뒤의 날이다", example = "2026-12-08")
    LocalDate startDate,

    @Schema(description = "끝나는 날. 선택이고 시작일이나 그 뒤의 날이다. 없으면 계속 먹이는 약이다", example = "2026-12-31")
    LocalDate endDate
) {

    public record DoseTime(
        @NotNull(message = "time은 필수입니다.")
        @JsonFormat(pattern = "HH:mm")
        @Schema(description = "복용 시각. HH:mm 형식이다", type = "string", example = "08:00")
        LocalTime time,

        @NotNull(message = "amount는 필수입니다.")
        @Schema(description = "그 시각의 양. 단위는 약의 단위다. 0보다 크고 999.9 이하이며 소수 첫째 자리까지다", example = "1")
        BigDecimal amount
    ) {
    }

    public NewPrescription toNewPrescription() {
        return NewPrescription.of(
            medicineId,
            repeatType,
            weekdays,
            intervalDays,
            dayOfMonth,
            doseTimes.stream()
                .map(doseTime -> NewDoseTime.of(doseTime.time(), doseTime.amount()))
                .toList(),
            startDate,
            endDate
        );
    }

}
