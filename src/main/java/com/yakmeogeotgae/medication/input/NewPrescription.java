package com.yakmeogeotgae.medication.input;

import com.yakmeogeotgae.medication.domain.RepeatType;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;

/** 반려동물에게 거는 처방. 반복 방식의 값(요일, 날수, 날짜)은 그 방식이 쓰는 것만 의미가 있다. */
@Builder(access = AccessLevel.PRIVATE)
public record NewPrescription(
    Long medicineId,
    RepeatType repeatType,
    List<DayOfWeek> weekdays,
    Integer intervalDays,
    Integer dayOfMonth,
    List<NewDoseTime> doseTimes,
    LocalDate startDate,
    LocalDate endDate
) {

    public static NewPrescription of(
        Long medicineId,
        RepeatType repeatType,
        List<DayOfWeek> weekdays,
        Integer intervalDays,
        Integer dayOfMonth,
        List<NewDoseTime> doseTimes,
        LocalDate startDate,
        LocalDate endDate
    ) {
        return NewPrescription.builder()
            .medicineId(medicineId)
            .repeatType(repeatType)
            .weekdays(weekdays)
            .intervalDays(intervalDays)
            .dayOfMonth(dayOfMonth)
            .doseTimes(doseTimes)
            .startDate(startDate)
            .endDate(endDate)
            .build();
    }

    /** 하루 중 먹이는 시각과 그 시각의 양. */
    @Builder(access = AccessLevel.PRIVATE)
    public record NewDoseTime(
        LocalTime time,
        BigDecimal amount
    ) {

        public static NewDoseTime of(LocalTime time, BigDecimal amount) {
            return NewDoseTime.builder()
                .time(time)
                .amount(amount)
                .build();
        }

    }

}
