package com.yakmeogeotgae.medication.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.ErrorCode;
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
        var status = EIGHT_O_CLOCK.progressStatusAt(LocalDateTime.of(TODAY, now), null);

        assertThat(status).isEqualTo(expected);
    }

    @Covers({"164:AC-8", "R-MED-16"})
    @ParameterizedTest
    @CsvSource({"07:00:00", "09:01:00"})
    void 먹임을_기록한_복용은_예정_시각에서_지난_시간과_관계없이_먹임이다(LocalTime now) {
        var status = EIGHT_O_CLOCK.progressStatusAt(LocalDateTime.of(TODAY, now), DoseRecordType.GIVEN);

        assertThat(status).isEqualTo(DoseProgressStatus.GIVEN);
    }

    @Covers({"164:AC-1", "164:AC-2", "164:AC-4", "164:AC-5", "R-MED-13"})
    @ParameterizedTest
    @CsvSource(textBlock = """
        2026-12-14T08:00, 2026-12-14T07:00:00
        2026-12-14T08:00, 2026-12-14T07:00:01
        2026-12-14T08:00, 2026-12-14T08:00:00
        2026-12-14T08:00, 2026-12-14T09:00:00
        2026-12-14T08:00, 2026-12-14T23:59:59
        2026-12-14T00:30, 2026-12-14T00:00:00
        2026-12-14T23:30, 2026-12-14T23:59:59
        """)
    void 예정_시각_1시간_전부터_예정한_날의_밤_12시_전까지_기록하면_누른_사람과_종류와_누른_시각의_기록이_생긴다(
        LocalDateTime scheduledAt,
        LocalDateTime now
    ) {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(scheduledAt)
            .create();

        var record = dose.record(5L, DoseRecordType.GIVEN, now);

        assertThat(record)
            .extracting(
                DoseRecord::getDoseId,
                DoseRecord::getRecorderId,
                DoseRecord::getType,
                DoseRecord::getRecordedAt
            )
            .containsExactly(101L, 5L, DoseRecordType.GIVEN, now);
    }

    @Covers({"164:AC-4", "164:AC-5", "R-MED-13"})
    @ParameterizedTest
    @CsvSource(textBlock = """
        2026-12-14T08:00, 2026-12-14T06:59:59, DOSE_RECORD_NOT_OPEN
        2026-12-14T00:30, 2026-12-13T23:59:00, DOSE_RECORD_NOT_OPEN
        2026-12-14T00:30, 2026-12-13T23:59:59, DOSE_RECORD_NOT_OPEN
        2026-12-14T23:30, 2026-12-15T00:00:00, DOSE_RECORD_CLOSED
        2026-12-14T08:00, 2026-12-15T00:00:01, DOSE_RECORD_CLOSED
        """)
    void 예정_시각_1시간_전보다_이르거나_예정한_날의_0시보다_이르거나_다음_날_0시부터_기록하면_거절된다(
        LocalDateTime scheduledAt,
        LocalDateTime now,
        ErrorCode expected
    ) {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(scheduledAt)
            .create();

        assertRejected(() -> dose.record(5L, DoseRecordType.GIVEN, now), expected);
    }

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
