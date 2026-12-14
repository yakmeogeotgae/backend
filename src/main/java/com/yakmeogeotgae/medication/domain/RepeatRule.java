package com.yakmeogeotgae.medication.domain;

import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** 방식이 쓰지 않는 값은 {@code null}이다. */
@Embeddable
public record RepeatRule(
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    RepeatType repeatType,

    @Convert(converter = WeekdaysConverter.class)
    @Column(length = 70)
    List<DayOfWeek> weekdays,

    Integer intervalDays,

    LocalDate intervalStartDate,

    Integer dayOfMonth
) {

    private static final int MIN_INTERVAL_DAYS = 2;
    private static final int MIN_DAY_OF_MONTH = 1;
    private static final int MAX_DAY_OF_MONTH = 31;

    public RepeatRule {
        if (repeatType == null) {
            throw CustomException.validation("repeatType", "반복 방식은 비어 있을 수 없습니다.");
        }

        weekdays = repeatType == RepeatType.WEEKDAYS ? validWeekdays(weekdays) : null;
        intervalDays = repeatType == RepeatType.EVERY_N_DAYS ? validIntervalDays(intervalDays) : null;
        intervalStartDate = repeatType == RepeatType.EVERY_N_DAYS ? validIntervalStartDate(intervalStartDate) : null;
        dayOfMonth = repeatType == RepeatType.MONTHLY ? validDayOfMonth(dayOfMonth) : null;
    }

    public boolean includes(LocalDate date) {
        return switch (repeatType) {
            case WEEKDAYS -> weekdays.contains(date.getDayOfWeek());
            case EVERY_N_DAYS -> isIntervalDay(date);
            case MONTHLY -> date.getDayOfMonth() == Math.min(dayOfMonth, date.lengthOfMonth());
            case DAILY -> true;
        };
    }

    public boolean countsFromOnOrBefore(LocalDate date) {
        return intervalStartDate != null && !intervalStartDate.isAfter(date);
    }

    public RepeatRule countingFrom(LocalDate date) {
        return new RepeatRule(repeatType, weekdays, intervalDays, date, dayOfMonth);
    }

    private boolean isIntervalDay(LocalDate date) {
        return !date.isBefore(intervalStartDate)
            && ChronoUnit.DAYS.between(intervalStartDate, date) % intervalDays == 0;
    }

    private static List<DayOfWeek> validWeekdays(List<DayOfWeek> weekdays) {
        if (weekdays == null || weekdays.isEmpty()) {
            throw CustomException.validation("weekdays", "요일 지정에는 요일이 하나 이상 있어야 합니다.");
        }

        return weekdays.stream()
            .distinct()
            .sorted()
            .toList();
    }

    private static Integer validIntervalDays(Integer intervalDays) {
        if (intervalDays == null || intervalDays < MIN_INTERVAL_DAYS) {
            throw CustomException.validation("intervalDays", "며칠마다의 날수는 2 이상이어야 합니다.");
        }

        return intervalDays;
    }

    private static LocalDate validIntervalStartDate(LocalDate intervalStartDate) {
        if (intervalStartDate == null) {
            throw CustomException.validation("nextDoseDate", "며칠마다는 다음에 먹일 날을 골라야 합니다.");
        }

        return intervalStartDate;
    }

    private static Integer validDayOfMonth(Integer dayOfMonth) {
        if (dayOfMonth == null || dayOfMonth < MIN_DAY_OF_MONTH || dayOfMonth > MAX_DAY_OF_MONTH) {
            throw CustomException.validation("dayOfMonth", "매달 같은 날의 날짜는 1 이상 31 이하여야 합니다.");
        }

        return dayOfMonth;
    }

}
