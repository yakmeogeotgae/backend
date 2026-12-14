package com.yakmeogeotgae.medication.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.THURSDAY;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class RepeatRuleTest {

    private static final LocalDate BASE_DATE = LocalDate.of(2026, 12, 15);

    @Covers({"123:AC-2", "125:AC-7", "R-MED-21"})
    @Test
    void 매일은_방식의_값을_가지지_않고_보낸_값을_버린다() {
        var rule = new RepeatRule(RepeatType.DAILY, List.of(MONDAY), 3, BASE_DATE, 15);

        assertThat(rule.repeatType()).isEqualTo(RepeatType.DAILY);
        assertThat(rule.weekdays()).isNull();
        assertThat(rule.intervalDays()).isNull();
        assertThat(rule.intervalStartDate()).isNull();
        assertThat(rule.dayOfMonth()).isNull();
    }

    @Covers({"123:AC-2", "125:AC-7", "R-MED-21"})
    @Test
    void 요일_지정은_요일을_월요일부터_한_번씩_가지고_다른_값을_버린다() {
        var rule = new RepeatRule(RepeatType.WEEKDAYS, List.of(FRIDAY, MONDAY, THURSDAY, MONDAY), 3, BASE_DATE, 15);

        assertThat(rule.repeatType()).isEqualTo(RepeatType.WEEKDAYS);
        assertThat(rule.weekdays()).containsExactly(MONDAY, THURSDAY, FRIDAY);
        assertThat(rule.intervalDays()).isNull();
        assertThat(rule.intervalStartDate()).isNull();
        assertThat(rule.dayOfMonth()).isNull();
    }

    @Covers({"123:AC-2", "125:AC-7", "R-MED-21"})
    @Test
    void 며칠마다는_날수와_기준일을_가지고_다른_값을_버린다() {
        var rule = new RepeatRule(RepeatType.EVERY_N_DAYS, List.of(MONDAY), 3, BASE_DATE, 15);

        assertThat(rule.repeatType()).isEqualTo(RepeatType.EVERY_N_DAYS);
        assertThat(rule.weekdays()).isNull();
        assertThat(rule.intervalDays()).isEqualTo(3);
        assertThat(rule.intervalStartDate()).isEqualTo(BASE_DATE);
        assertThat(rule.dayOfMonth()).isNull();
    }

    @Covers({"123:AC-2", "125:AC-7", "R-MED-21"})
    @Test
    void 매달_같은_날은_날짜를_가지고_다른_값을_버린다() {
        var rule = new RepeatRule(RepeatType.MONTHLY, List.of(MONDAY), 3, BASE_DATE, 15);

        assertThat(rule.repeatType()).isEqualTo(RepeatType.MONTHLY);
        assertThat(rule.weekdays()).isNull();
        assertThat(rule.intervalDays()).isNull();
        assertThat(rule.intervalStartDate()).isNull();
        assertThat(rule.dayOfMonth()).isEqualTo(15);
    }

    @Covers({"123:AC-3", "R-MED-21"})
    @Test
    void 요일_지정에_요일이_없으면_거절한다() {
        assertRejectedField(() -> new RepeatRule(RepeatType.WEEKDAYS, null, null, null, null), "weekdays");
    }

    @Covers({"123:AC-3", "R-MED-21"})
    @Test
    void 요일_지정의_요일이_비었으면_거절한다() {
        List<DayOfWeek> empty = List.of();

        assertRejectedField(() -> new RepeatRule(RepeatType.WEEKDAYS, empty, null, null, null), "weekdays");
    }

    @Covers({"123:AC-3", "R-MED-21"})
    @ParameterizedTest
    @NullSource
    @ValueSource(ints = 1)
    void 며칠마다의_날수가_없거나_1이면_거절한다(Integer intervalDays) {
        assertRejectedField(
            () -> new RepeatRule(RepeatType.EVERY_N_DAYS, null, intervalDays, BASE_DATE, null),
            "intervalDays"
        );
    }

    @Covers({"123:AC-3", "R-MED-21"})
    @Test
    void 며칠마다의_날수가_2이면_받는다() {
        var rule = new RepeatRule(RepeatType.EVERY_N_DAYS, null, 2, BASE_DATE, null);

        assertThat(rule.intervalDays()).isEqualTo(2);
    }

    @Covers({"125:AC-5", "R-MED-21"})
    @Test
    void 며칠마다의_기준일이_없으면_다음에_먹일_날을_알려_주고_거절한다() {
        assertRejectedField(() -> new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, null, null), "nextDoseDate");
    }

    @Covers({"123:AC-3", "R-MED-21"})
    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, 32})
    void 매달_같은_날의_날짜가_없거나_0이거나_32이면_거절한다(Integer dayOfMonth) {
        assertRejectedField(() -> new RepeatRule(RepeatType.MONTHLY, null, null, null, dayOfMonth), "dayOfMonth");
    }

    @Covers({"123:AC-3", "R-MED-21"})
    @ParameterizedTest
    @ValueSource(ints = {1, 31})
    void 매달_같은_날의_날짜가_1이거나_31이면_받는다(int dayOfMonth) {
        var rule = new RepeatRule(RepeatType.MONTHLY, null, null, null, dayOfMonth);

        assertThat(rule.dayOfMonth()).isEqualTo(dayOfMonth);
    }

    @Covers("161:AC-2")
    @Test
    void 매일은_어느_날이든_먹이는_날이다() {
        var rule = new RepeatRule(RepeatType.DAILY, null, null, null, null);

        assertThat(rule.includes(BASE_DATE)).isTrue();
    }

    @Covers({"161:AC-3", "161:AC-4"})
    @ParameterizedTest
    @CsvSource({"0, true", "1, false"})
    void 요일_지정은_고른_요일만_먹이는_날이다(long daysFromTuesday, boolean doseDay) {
        var rule = new RepeatRule(RepeatType.WEEKDAYS, List.of(DayOfWeek.TUESDAY), null, null, null);

        assertThat(rule.includes(BASE_DATE.plusDays(daysFromTuesday))).isEqualTo(doseDay);
    }

    @Covers({"161:AC-5", "161:AC-6"})
    @ParameterizedTest
    @CsvSource({"-3, false", "-1, false", "0, true", "1, false", "2, false", "3, true", "4, false", "6, true"})
    void 며칠마다는_기준일부터_날수의_배수만큼_지난_날이_먹이는_날이다(long daysFromStart, boolean doseDay) {
        var rule = new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, BASE_DATE, null);

        assertThat(rule.includes(BASE_DATE.plusDays(daysFromStart))).isEqualTo(doseDay);
    }

    @Covers({"161:AC-7", "161:AC-8", "161:AC-9"})
    @ParameterizedTest
    @CsvSource({
        "15, 2026-12-15, true",
        "15, 2026-12-14, false",
        "31, 2026-12-31, true",
        "31, 2026-12-30, false",
        "30, 2026-12-31, false",
        "31, 2026-11-30, true",
        "31, 2027-02-28, true",
        "31, 2027-02-27, false"
    })
    void 매달_같은_날은_고른_날짜와_그_날짜가_없는_달의_마지막_날이_먹이는_날이다(int dayOfMonth, LocalDate date, boolean doseDay) {
        var rule = new RepeatRule(RepeatType.MONTHLY, null, null, null, dayOfMonth);

        assertThat(rule.includes(date)).isEqualTo(doseDay);
    }

}
