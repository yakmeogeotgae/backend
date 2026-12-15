package com.yakmeogeotgae.medication.dto.query;

import java.time.YearMonth;
import lombok.AccessLevel;
import lombok.Builder;

/** 복용 달력의 조건. 반려동물이 없으면 가족과 함께 있는 반려동물 모두이고, 달이 없으면 이번 달이다. */
@Builder(access = AccessLevel.PRIVATE)
public record FindDoseMark(
    Long petId,
    YearMonth month
) {

    public static FindDoseMark of(Long petId, YearMonth month) {
        return FindDoseMark.builder()
            .petId(petId)
            .month(month)
            .build();
    }

}
