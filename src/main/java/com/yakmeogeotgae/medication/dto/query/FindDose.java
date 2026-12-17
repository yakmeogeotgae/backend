package com.yakmeogeotgae.medication.dto.query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Builder;

/** 복용 목록의 조건. 반려동물이 없으면 가족과 함께 있는 반려동물 모두이고, 날짜가 없으면 오늘이다. */
@Builder(access = AccessLevel.PRIVATE)
public record FindDose(
    Long petId,
    LocalDate date
) {

    public static FindDose of(Long petId, LocalDate date) {
        return FindDose.builder()
            .petId(petId)
            .date(date)
            .build();
    }

    public LocalDate dateOrToday(LocalDateTime now) {
        return Objects.requireNonNullElse(date, now.toLocalDate());
    }

}
