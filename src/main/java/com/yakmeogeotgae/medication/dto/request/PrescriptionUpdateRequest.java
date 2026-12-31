package com.yakmeogeotgae.medication.dto.request;

import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.dto.command.NewPrescription.NewDoseTime;
import com.yakmeogeotgae.medication.dto.command.UpdatePrescription;
import com.yakmeogeotgae.medication.dto.request.PrescriptionCreateRequest.DoseTime;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public record PrescriptionUpdateRequest(
    @NotNull(message = "repeatType은 필수입니다.")
    @Schema(description = "반복 방식. DAILY(매일), WEEKDAYS(요일 지정), EVERY_N_DAYS(며칠마다), MONTHLY(매달 같은 날) 중 하나다", example = "EVERY_N_DAYS")
    RepeatType repeatType,

    @Schema(description = "요일 지정의 요일. WEEKDAYS일 때 하나 이상 보낸다. MONDAY~SUNDAY 중에서 고른다. 같은 요일은 한 번으로 저장한다", example = "[\"MONDAY\", \"THURSDAY\"]")
    List<@NotNull(message = "weekdays의 항목은 비울 수 없습니다.") DayOfWeek> weekdays,

    @Schema(description = "며칠마다의 날수. EVERY_N_DAYS일 때 보낸다. 2 이상의 정수다", example = "3")
    Integer intervalDays,

    @Schema(description = "매달 같은 날의 날짜. MONTHLY일 때 보낸다. 1~31의 정수다", example = "15")
    Integer dayOfMonth,

    @Schema(description = "다음에 먹일 날. EVERY_N_DAYS일 때 보낸다. 내일이나 그 뒤의 날이고, 이 날부터 날수를 센다", example = "2026-12-15")
    LocalDate nextDoseDate,

    @NotNull(message = "doseTimes는 필수입니다.")
    @Schema(description = "하루의 복용 시각과 그 시각의 양. 하나 이상 10개 이하이고 같은 시각은 한 번만 넣는다. 보낸 것만 남는다", example = "[{\"time\": \"09:00\", \"amount\": 0.5}, {\"time\": \"20:00\", \"amount\": 1}]")
    List<@NotNull(message = "doseTimes의 항목은 비울 수 없습니다.") @Valid DoseTime> doseTimes,

    @Schema(description = "끝나는 날. 선택이고 오늘이나 그 뒤이면서 시작일이나 그 뒤의 날이다. 없으면 계속 먹이는 약이다", example = "2026-12-31")
    LocalDate endDate
) {

    public UpdatePrescription toUpdatePrescription(Long prescriptionId) {
        return UpdatePrescription.of(
            prescriptionId,
            repeatType,
            weekdays,
            intervalDays,
            dayOfMonth,
            nextDoseDate,
            doseTimes.stream()
                .map(doseTime -> NewDoseTime.of(doseTime.time(), doseTime.amount()))
                .toList(),
            endDate
        );
    }

}
