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

/**
 * 처방의 약을 먹이는 날을 정하는 반복 일정(R-MED-21). 방식이 쓰는 값만 가지고, 쓰지 않는 값은 버린다. 며칠마다의 하한 2일과 날짜의 범위 1~31일은 티켓 담당자의
 * 결정이다(#123).
 */
@Embeddable
public record RepeatRule(
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    RepeatType repeatType,

    /** 요일 지정의 요일. 월요일부터 한 번씩 있다. */
    @Convert(converter = WeekdaysConverter.class)
    @Column(length = 70)
    List<DayOfWeek> weekdays,

    /** 며칠마다의 날수. */
    Integer intervalDays,

    /** 며칠마다의 기준일. 이 날부터 날수를 센다. */
    LocalDate intervalStartDate,

    /** 매달 같은 날의 날짜. */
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

    /** 그날이 먹이는 날인지 답한다. 매달 같은 날은 고른 날짜가 없는 달이면 마지막 날이 먹이는 날이다(RX-11). */
    public boolean includes(LocalDate date) {
        return switch (repeatType) {
            case WEEKDAYS -> weekdays.contains(date.getDayOfWeek());
            case EVERY_N_DAYS -> isIntervalDay(date);
            case MONTHLY -> date.getDayOfMonth() == Math.min(dayOfMonth, date.lengthOfMonth());
            case DAILY -> true;
        };
    }

    /** 며칠마다의 기준일이 그날이거나 그 앞인지 답한다. 다른 방식은 기준일이 없어 아니다. */
    public boolean countsFromOnOrBefore(LocalDate date) {
        return intervalStartDate != null && !intervalStartDate.isAfter(date);
    }

    /** 기준일이 그날인 반복 일정을 만든다. 며칠마다가 아니면 기준일이 없어 같은 일정이다. */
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
