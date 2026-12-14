package com.yakmeogeotgae.medication.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DoseTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    private static final Dose EIGHT_O_CLOCK = Dose.schedule(
        10L,
        TODAY,
        new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE)
    );

    @Covers({"163:AC-3", "163:AC-4", "R-MED-16"})
    @ParameterizedTest
    @CsvSource(textBlock = """
        07:59:59, PENDING
        08:00:00, PENDING
        08:59:00, PENDING
        09:00:00, PENDING
        09:00:59, PENDING
        09:01:00, MISSED
        09:02:00, MISSED
        """)
    void 기록이_없는_복용은_예정_시각에서_1시간_0분까지_아직_먹이지_않음이고_1시간_1분부터_놓침이다(
        LocalTime now,
        DoseProgressStatus expected
    ) {
        var status = EIGHT_O_CLOCK.progressStatusAt(LocalDateTime.of(TODAY, now));

        assertThat(status).isEqualTo(expected);
    }

}
