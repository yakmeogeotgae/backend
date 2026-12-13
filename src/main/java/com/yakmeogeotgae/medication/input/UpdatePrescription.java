package com.yakmeogeotgae.medication.input;

import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.input.NewPrescription.NewDoseTime;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;

/**
 * 처방의 수정. 반복 일정, 복용 시각, 끝나는 날을 통째로 바꾼다. 반복 방식의 값(요일, 날수와 다음에 먹일 날, 날짜)은 그 방식이 쓰는 것만 의미가 있다. 끝나는 날이 null이면
 * 계속 먹이는 약이다.
 */
@Builder(access = AccessLevel.PRIVATE)
public record UpdatePrescription(
    Long prescriptionId,
    RepeatType repeatType,
    List<DayOfWeek> weekdays,
    Integer intervalDays,
    Integer dayOfMonth,
    LocalDate nextDoseDate,
    List<NewDoseTime> doseTimes,
    LocalDate endDate
) {

    public static UpdatePrescription of(
        Long prescriptionId,
        RepeatType repeatType,
        List<DayOfWeek> weekdays,
        Integer intervalDays,
        Integer dayOfMonth,
        LocalDate nextDoseDate,
        List<NewDoseTime> doseTimes,
        LocalDate endDate
    ) {
        return UpdatePrescription.builder()
            .prescriptionId(prescriptionId)
            .repeatType(repeatType)
            .weekdays(weekdays)
            .intervalDays(intervalDays)
            .dayOfMonth(dayOfMonth)
            .nextDoseDate(nextDoseDate)
            .doseTimes(doseTimes)
            .endDate(endDate)
            .build();
    }

}
