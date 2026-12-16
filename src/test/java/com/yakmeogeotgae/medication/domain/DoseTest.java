package com.yakmeogeotgae.medication.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;

class DoseTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    private static final Dose EIGHT_O_CLOCK = Dose.schedule(
        10L,
        TODAY,
        new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE)
    );

    @Covers({"163:AC-3", "163:AC-4", "166:AC-2", "R-MED-16"})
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

    @Covers({"164:AC-8", "165:AC-7", "R-MED-16"})
    @ParameterizedTest
    @CsvSource(textBlock = """
        GIVEN,   07:00:00, GIVEN
        GIVEN,   09:01:00, GIVEN
        SKIPPED, 07:00:00, SKIPPED
        SKIPPED, 09:01:00, SKIPPED
        """)
    void 기록한_복용은_예정_시각에서_지난_시간과_관계없이_먹임이면_먹임이고_건너뛰기이면_건너뜀이다(
        DoseRecordType recordType,
        LocalTime now,
        DoseProgressStatus expected
    ) {
        var status = EIGHT_O_CLOCK.progressStatusAt(LocalDateTime.of(TODAY, now), recordType);

        assertThat(status).isEqualTo(expected);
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

        var record = dose.record(5L, DoseRecordType.GIVEN, null, now);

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

        assertRejected(() -> dose.record(5L, DoseRecordType.GIVEN, null, now), expected);
    }

    @Covers({"165:AC-1", "R-MED-13"})
    @ParameterizedTest
    @CsvSource(textBlock = """
        2026-12-14T20:00, 2026-12-14T00:00:00
        2026-12-14T08:00, 2026-12-14T09:01:00
        2026-12-14T08:00, 2026-12-14T23:59:59
        """)
    void 예정한_날의_0시부터_다음_날_0시_전까지_건너뛰면_누른_사람과_건너뜀과_누른_시각의_기록이_생긴다(
        LocalDateTime scheduledAt,
        LocalDateTime now
    ) {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(scheduledAt)
            .create();

        var record = dose.record(5L, DoseRecordType.SKIPPED, null, now);

        assertThat(record)
            .extracting(
                DoseRecord::getDoseId,
                DoseRecord::getRecorderId,
                DoseRecord::getType,
                DoseRecord::getRecordedAt
            )
            .containsExactly(101L, 5L, DoseRecordType.SKIPPED, now);
    }

    @Covers({"165:AC-4", "R-MED-13"})
    @ParameterizedTest
    @CsvSource({"2026-12-15T00:00:00", "2026-12-15T00:00:01"})
    void 예정한_날의_다음_날_0시부터_건너뛰면_기록을_마감했다고_거절된다(LocalDateTime now) {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(LocalDateTime.of(2026, 12, 14, 20, 0))
            .create();

        assertRejected(() -> dose.record(5L, DoseRecordType.SKIPPED, null, now), ErrorCode.DOSE_RECORD_CLOSED);
    }

    @Covers({"165:AC-2", "R-MED-27"})
    @ParameterizedTest
    @NullSource
    @MethodSource("reasonsWithinLimit")
    void 사유_없이_또는_200자_이하의_사유로_건너뛰면_보낸_그대로의_사유가_기록에_남는다(String reason) {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(LocalDateTime.of(2026, 12, 14, 20, 0))
            .create();

        var record = dose.record(5L, DoseRecordType.SKIPPED, reason, LocalDateTime.of(2026, 12, 14, 20, 0));

        assertThat(record.getReason()).isEqualTo(reason);
    }

    @Covers({"165:AC-3", "R-MED-27"})
    @Test
    void 사유가_201자이면_사유를_알려_주며_거절된다() {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(LocalDateTime.of(2026, 12, 14, 20, 0))
            .create();
        var reason = "가".repeat(201);

        assertRejectedField(
            () -> dose.record(5L, DoseRecordType.SKIPPED, reason, LocalDateTime.of(2026, 12, 14, 20, 0)),
            "reason"
        );
    }

    @Covers({"166:AC-1", "R-MED-13", "R-MED-15"})
    @ParameterizedTest
    @CsvSource(textBlock = """
        GIVEN,   2026-12-14T08:00:00
        SKIPPED, 2026-12-14T08:00:00
        GIVEN,   2026-12-14T23:59:59
        """)
    void 기록을_남긴_회원이_예정한_날의_밤_12시_전에_취소하면_기록이_없어진다(DoseRecordType type, LocalDateTime now) {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(LocalDateTime.of(2026, 12, 14, 8, 0))
            .create();
        var record = dose.record(5L, type, null, LocalDateTime.of(2026, 12, 14, 8, 0));

        dose.cancelRecord(record, 5L, now);

        assertThat(record)
            .extracting(DoseRecord::isDeleted, DoseRecord::getDeletedAt)
            .containsExactly(true, now);
    }

    @Covers({"166:AC-4", "R-MED-15"})
    @Test
    void 다른_구성원이_남긴_기록을_취소하면_권한이_없다고_거절되고_기록이_남는다() {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(LocalDateTime.of(2026, 12, 14, 8, 0))
            .create();
        var record = dose.record(5L, DoseRecordType.GIVEN, null, LocalDateTime.of(2026, 12, 14, 8, 0));

        assertRejected(
            () -> dose.cancelRecord(record, 6L, LocalDateTime.of(2026, 12, 14, 8, 5)),
            ErrorCode.DEFAULT_FORBIDDEN
        );
        assertThat(record.isDeleted()).isFalse();
    }

    @Covers({"166:AC-5", "R-MED-13"})
    @ParameterizedTest
    @CsvSource({"2026-12-15T00:00:00", "2026-12-15T00:00:01"})
    void 예정한_날의_다음_날_0시부터_취소하면_기록을_마감했다고_거절되고_기록이_남는다(LocalDateTime now) {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(LocalDateTime.of(2026, 12, 14, 23, 30))
            .create();
        var record = dose.record(5L, DoseRecordType.GIVEN, null, LocalDateTime.of(2026, 12, 14, 23, 30));

        assertRejected(() -> dose.cancelRecord(record, 5L, now), ErrorCode.DOSE_RECORD_CLOSED);
        assertThat(record.isDeleted()).isFalse();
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

    @Covers({"195:AC-4", "195:AC-5", "195:AC-6", "R-MED-16", "R-NOTI-13"})
    @ParameterizedTest
    @CsvSource(textBlock = """
        2026-12-14T08:00, 2026-12-14T07:59:59, false
        2026-12-14T08:00, 2026-12-14T08:00:00, true
        2026-12-14T08:00, 2026-12-14T08:00:59, true
        2026-12-14T08:00, 2026-12-14T08:01:00, false
        2026-12-14T08:00, 2026-12-14T09:00:59, false
        2026-12-14T08:00, 2026-12-14T09:01:00, true
        2026-12-14T08:00, 2026-12-14T09:01:59, true
        2026-12-14T08:00, 2026-12-14T09:02:00, false
        2026-12-14T22:58, 2026-12-14T23:59:00, true
        2026-12-14T22:59, 2026-12-14T22:59:00, true
        2026-12-14T22:59, 2026-12-15T00:00:00, false
        2026-12-14T23:00, 2026-12-15T00:01:00, false
        2026-12-15T00:00, 2026-12-15T00:00:20, true
        """)
    void 예정_시각의_1분과_기록을_마감하기_전에_놓침이_되는_1분에만_그_예정_시각의_복용을_알린다(
        LocalDateTime scheduledAt,
        LocalDateTime now,
        boolean expected
    ) {
        var scheduledAts = Dose.scheduledAtsToRemind(now);

        assertThat(scheduledAts.contains(scheduledAt)).isEqualTo(expected);
    }

    /** 길이는 글자 수로 센다. 이모지 200개는 UTF-16으로 400자다. */
    private static Stream<String> reasonsWithinLimit() {
        return Stream.of("병원에서 저녁 약은 먹이지 말라고 함", "가".repeat(200), "😀".repeat(200));
    }

}
