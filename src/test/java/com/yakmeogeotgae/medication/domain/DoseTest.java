package com.yakmeogeotgae.medication.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DoseTest {

    @Covers({"162:AC-1", "R-MED-7"})
    @ParameterizedTest
    @CsvSource({"07:59:59, true", "08:00:00, false", "08:00:01, false"})
    void 예정_시각이_그_시각보다_뒤인_복용만_뒤라고_답한다(LocalTime time, boolean expected) {
        var date = LocalDate.of(2026, 12, 14);
        var dose = Dose.schedule(1L, date, new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE));

        var scheduledAfter = dose.isScheduledAfter(date.atTime(time));

        assertThat(scheduledAfter).isEqualTo(expected);
    }

}
