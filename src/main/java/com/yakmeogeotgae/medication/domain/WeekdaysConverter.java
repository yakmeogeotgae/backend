package com.yakmeogeotgae.medication.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** 요일 지정의 요일을 쉼표로 이은 한 컬럼에 둔다. 예: {@code MONDAY,THURSDAY} */
@Converter
public class WeekdaysConverter implements AttributeConverter<List<DayOfWeek>, String> {

    private static final String DELIMITER = ",";

    @Override
    public String convertToDatabaseColumn(List<DayOfWeek> weekdays) {
        if (weekdays == null) {
            return null;
        }

        return weekdays.stream()
            .map(DayOfWeek::name)
            .collect(Collectors.joining(DELIMITER));
    }

    @Override
    public List<DayOfWeek> convertToEntityAttribute(String column) {
        if (column == null) {
            return null;
        }

        return Arrays.stream(column.split(DELIMITER))
            .map(DayOfWeek::valueOf)
            .toList();
    }

}
