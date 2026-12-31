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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DoseTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    private static final Dose EIGHT_O_CLOCK = Dose.schedule(
        10L,
        TODAY,
        new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE)
    );

    @ParameterizedTest
    @CsvSource({"09:00:59, PENDING", "09:01:00, MISSED"})
    void 기록이_없는_복용은_예정_시각에서_1시간_0분까지_아직_먹이지_않음이고_1시간_1분부터_놓침이다(
        LocalTime now,
        DoseProgressStatus expected
    ) {
        var status = EIGHT_O_CLOCK.progressStatusAt(LocalDateTime.of(TODAY, now), null);

        assertThat(status).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"GIVEN, GIVEN", "SKIPPED, SKIPPED"})
    void 기록한_복용은_놓칠_시간이_지나도_먹임이면_먹임이고_건너뛰기이면_건너뜀이다(
        DoseRecordType recordType,
        DoseProgressStatus expected
    ) {
        var status = EIGHT_O_CLOCK.progressStatusAt(TODAY.atTime(9, 1), recordType);

        assertThat(status).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
        GIVEN,   2026-12-14T08:00, 2026-12-14T07:00
        GIVEN,   2026-12-14T00:30, 2026-12-14T00:00
        SKIPPED, 2026-12-14T20:00, 2026-12-14T00:00
        """)
    void 먹임은_예정_시각_1시간_전과_예정한_날의_0시_가운데_늦은_때부터_건너뛰기는_예정한_날의_0시부터_기록한다(
        DoseRecordType type,
        LocalDateTime scheduledAt,
        LocalDateTime opensAt
    ) {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(scheduledAt)
            .create();

        assertRejected(
            () -> dose.record(5L, type, null, opensAt.minusSeconds(1)),
            ErrorCode.DOSE_RECORD_NOT_OPEN
        );

        var record = dose.record(5L, type, null, opensAt);
        assertThat(record)
            .extracting(
                DoseRecord::getDoseId,
                DoseRecord::getRecorderId,
                DoseRecord::getType,
                DoseRecord::getRecordedAt
            )
            .containsExactly(101L, 5L, type, opensAt);
    }

    @Test
    void 예정한_날의_밤_12시_전까지_기록하고_다음_날_0시부터는_마감했다고_거절된다() {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(TODAY.atTime(23, 30))
            .create();
        var lastSecond = TODAY.atTime(23, 59, 59);

        var record = dose.record(5L, DoseRecordType.GIVEN, null, lastSecond);

        assertThat(record.getRecordedAt()).isEqualTo(lastSecond);
        assertRejected(
            () -> dose.record(5L, DoseRecordType.GIVEN, null, TODAY.plusDays(1).atStartOfDay()),
            ErrorCode.DOSE_RECORD_CLOSED
        );
    }

    /** 길이는 글자 수로 센다. 이모지 200개는 UTF-16으로 400자다. */
    @ParameterizedTest
    @ValueSource(strings = {"가", "😀"})
    void 사유가_201자이면_사유를_알려_주며_거절되고_200자이면_그대로_남는다(String letter) {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(TODAY.atTime(20, 0))
            .create();
        var reason = letter.repeat(200);

        assertRejectedField(
            () -> dose.record(5L, DoseRecordType.SKIPPED, letter.repeat(201), TODAY.atTime(20, 0)),
            "reason"
        );

        var record = dose.record(5L, DoseRecordType.SKIPPED, reason, TODAY.atTime(20, 0));
        assertThat(record.getReason()).isEqualTo(reason);
    }

    @Test
    void 기록을_남긴_회원이_다음_날_0시부터_취소하면_거절되고_예정한_날의_밤_12시_전에_취소하면_기록이_없어진다() {
        var dose = DoseFixture.dose()
            .id(101L)
            .scheduledAt(TODAY.atTime(8, 0))
            .create();
        var record = dose.record(5L, DoseRecordType.GIVEN, null, TODAY.atTime(8, 0));
        var lastSecond = TODAY.atTime(23, 59, 59);

        assertRejected(
            () -> dose.cancelRecord(record, 5L, TODAY.plusDays(1).atStartOfDay()),
            ErrorCode.DOSE_RECORD_CLOSED
        );
        assertThat(record.isDeleted()).isFalse();

        dose.cancelRecord(record, 5L, lastSecond);
        assertThat(record)
            .extracting(DoseRecord::isDeleted, DoseRecord::getDeletedAt)
            .containsExactly(true, lastSecond);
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

    @ParameterizedTest
    @CsvSource({"07:59:59, true", "08:00:00, false"})
    void 예정_시각이_그_시각보다_뒤인_복용만_뒤라고_답한다(LocalTime time, boolean expected) {
        var date = LocalDate.of(2026, 12, 14);
        var dose = Dose.schedule(1L, date, new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE));

        var scheduledAfter = dose.isScheduledAfter(date.atTime(time));

        assertThat(scheduledAfter).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
        2026-12-14T08:00, 2026-12-14T07:59:59, false
        2026-12-14T08:00, 2026-12-14T08:00:59, true
        2026-12-14T08:00, 2026-12-14T08:01:00, false
        2026-12-14T08:00, 2026-12-14T09:00:59, false
        2026-12-14T08:00, 2026-12-14T09:01:59, true
        2026-12-14T08:00, 2026-12-14T09:02:00, false
        2026-12-14T22:58, 2026-12-14T23:59:00, true
        2026-12-14T22:59, 2026-12-15T00:00:00, false
        """)
    void 예정_시각의_1분과_기록을_마감하기_전에_놓침이_되는_1분에만_그_예정_시각의_복용을_알린다(
        LocalDateTime scheduledAt,
        LocalDateTime now,
        boolean expected
    ) {
        var scheduledAts = Dose.scheduledAtsToRemind(now);

        assertThat(scheduledAts.contains(scheduledAt)).isEqualTo(expected);
    }

}
