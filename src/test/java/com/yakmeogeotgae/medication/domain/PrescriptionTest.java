package com.yakmeogeotgae.medication.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PrescriptionTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    private static final RepeatRule DAILY = new RepeatRule(RepeatType.DAILY, null, null, null, null);

    private static final DoseTime EIGHT_ONE = new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE);

    @Covers("123:AC-8")
    @Test
    void 끝나는_날_없이_처방을_걸면_끝나는_날이_없다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);

        assertThat(prescription.getEndDate()).isNull();
    }

    @Covers({"123:AC-15", "R-MED-5"})
    @Test
    void 복용_시각이_비었으면_거절한다() {
        assertRejectedField(() -> prescribeWith(List.of(), TODAY, null), "doseTimes");
    }

    @Covers({"123:AC-5", "R-MED-5"})
    @Test
    void 같은_복용_시각을_두_번_넣으면_양이_달라도_거절한다() {
        var duplicated = new DoseTime(LocalTime.of(8, 0), new BigDecimal("0.5"));

        assertRejectedField(() -> prescribeWith(List.of(EIGHT_ONE, duplicated), TODAY, null), "doseTimes");
    }

    @Covers({"123:AC-7", "R-MED-19"})
    @Test
    void 시작일이_어제이면_거절한다() {
        assertRejectedField(() -> prescribeWith(List.of(EIGHT_ONE), TODAY.minusDays(1), null), "startDate");
    }

    @Covers({"123:AC-7", "R-MED-19"})
    @ParameterizedTest
    @ValueSource(longs = {0, 1})
    void 시작일이_오늘이거나_내일이면_받는다(long daysFromToday) {
        var startDate = TODAY.plusDays(daysFromToday);

        var prescription = prescribeWith(List.of(EIGHT_ONE), startDate, null);

        assertThat(prescription.getStartDate()).isEqualTo(startDate);
    }

    @Covers({"123:AC-9", "R-MED-20"})
    @Test
    void 끝나는_날이_시작일의_전날이면_거절한다() {
        var startDate = TODAY.plusDays(3);

        assertRejectedField(() -> prescribeWith(List.of(EIGHT_ONE), startDate, startDate.minusDays(1)), "endDate");
    }

    @Covers({"123:AC-9", "R-MED-20"})
    @Test
    void 끝나는_날이_시작일과_같으면_받는다() {
        var startDate = TODAY.plusDays(3);

        var prescription = prescribeWith(List.of(EIGHT_ONE), startDate, startDate);

        assertThat(prescription.getEndDate()).isEqualTo(startDate);
    }

    @Covers("125:AC-1")
    @Test
    void 처방을_수정하면_반복_일정과_끝나는_날이_바뀌고_반려동물과_약과_시작일은_그대로다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);
        var rule = new RepeatRule(RepeatType.MONTHLY, null, null, null, 15);

        prescription.update(rule, List.of(EIGHT_ONE), TODAY.plusDays(30), TODAY);

        assertThat(prescription.getRepeatRule()).isEqualTo(rule);
        assertThat(prescription.getEndDate()).isEqualTo(TODAY.plusDays(30));
        assertThat(prescription.getPetId()).isEqualTo(7L);
        assertThat(prescription.getMedicineId()).isEqualTo(3L);
        assertThat(prescription.getStartDate()).isEqualTo(TODAY);
    }

    @Covers("125:AC-11")
    @Test
    void 끝나는_날_없이_수정하면_끝나는_날이_없어진다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, TODAY.plusDays(10));

        prescription.update(DAILY, List.of(EIGHT_ONE), null, TODAY);

        assertThat(prescription.getEndDate()).isNull();
    }

    @Covers({"125:AC-8", "R-MED-5"})
    @Test
    void 복용_시각이_비었거나_같은_시각이_있게_수정하면_거절한다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);
        var duplicated = new DoseTime(LocalTime.of(8, 0), new BigDecimal("0.5"));

        assertRejectedField(() -> prescription.update(DAILY, List.of(), null, TODAY), "doseTimes");
        assertRejectedField(() -> prescription.update(DAILY, List.of(EIGHT_ONE, duplicated), null, TODAY), "doseTimes");
    }

    @Covers({"125:AC-9", "R-MED-22"})
    @Test
    void 끝나는_날을_어제로_수정하면_거절하고_처방은_바뀌지_않는다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY.minusDays(5), null, TODAY.minusDays(5));
        var rule = new RepeatRule(RepeatType.MONTHLY, null, null, null, 15);

        assertRejectedField(() -> prescription.update(rule, List.of(EIGHT_ONE), TODAY.minusDays(1), TODAY), "endDate");
        assertThat(prescription.getRepeatRule()).isEqualTo(DAILY);
        assertThat(prescription.getEndDate()).isNull();
    }

    @Covers({"125:AC-9", "R-MED-22"})
    @ParameterizedTest
    @ValueSource(longs = {0, 1})
    void 끝나는_날을_오늘이나_내일로_수정하면_받는다(long daysFromToday) {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY.minusDays(5), null, TODAY.minusDays(5));

        prescription.update(DAILY, List.of(EIGHT_ONE), TODAY.plusDays(daysFromToday), TODAY);

        assertThat(prescription.getEndDate()).isEqualTo(TODAY.plusDays(daysFromToday));
    }

    @Covers({"125:AC-10", "R-MED-20"})
    @Test
    void 시작_전_처방의_끝나는_날을_시작일의_전날로_수정하면_거절한다() {
        var startDate = TODAY.plusDays(3);
        var prescription = prescribeWith(List.of(EIGHT_ONE), startDate, null);

        assertRejectedField(
            () -> prescription.update(DAILY, List.of(EIGHT_ONE), startDate.minusDays(1), TODAY),
            "endDate"
        );
    }

    @Covers({"125:AC-10", "R-MED-20"})
    @Test
    void 시작_전_처방의_끝나는_날을_시작일과_같은_날로_수정하면_받는다() {
        var startDate = TODAY.plusDays(3);
        var prescription = prescribeWith(List.of(EIGHT_ONE), startDate, null);

        prescription.update(DAILY, List.of(EIGHT_ONE), startDate, TODAY);

        assertThat(prescription.getEndDate()).isEqualTo(startDate);
    }

    @Covers({"125:AC-5", "R-MED-23"})
    @ParameterizedTest
    @ValueSource(longs = {-1, 0})
    void 기준일이_어제나_오늘인_며칠마다로_수정하면_거절한다(long daysFromToday) {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);
        var rule = new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, TODAY.plusDays(daysFromToday), null);

        assertRejectedField(() -> prescription.update(rule, List.of(EIGHT_ONE), null, TODAY), "nextDoseDate");
    }

    @Covers({"125:AC-4", "R-MED-23"})
    @Test
    void 기준일이_내일인_며칠마다로_수정하면_받는다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);
        var rule = new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, TODAY.plusDays(1), null);

        prescription.update(rule, List.of(EIGHT_ONE), null, TODAY);

        assertThat(prescription.getRepeatRule()).isEqualTo(rule);
    }

    @Covers("126:AC-1")
    @Test
    void 건_처방은_진행_중이고_종료한_시각이_없다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);

        assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ACTIVE);
        assertThat(prescription.getEndedAt()).isNull();
    }

    @Covers("126:AC-1")
    @Test
    void 처방을_종료하면_종료_상태와_종료한_시각이_남고_반복_일정과_시작일과_끝나는_날은_그대로다() {
        var endDate = TODAY.plusDays(30);
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, endDate);
        var now = LocalDateTime.of(2026, 12, 10, 9, 30);

        prescription.end(now);

        assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ENDED);
        assertThat(prescription.getEndedAt()).isEqualTo(now);
        assertThat(prescription.getRepeatRule()).isEqualTo(DAILY);
        assertThat(prescription.getStartDate()).isEqualTo(TODAY);
        assertThat(prescription.getEndDate()).isEqualTo(endDate);
    }

    @Covers("187:AC-6")
    @Test
    void 종료하지_않은_처방만_진행_중이다() {
        var inProgress = prescribeWith(List.of(EIGHT_ONE), TODAY, null);
        var ended = prescribeWith(List.of(EIGHT_ONE), TODAY, null);
        ended.end(TODAY.atStartOfDay());

        assertThat(inProgress.isInProgress()).isTrue();
        assertThat(ended.isInProgress()).isFalse();
    }

    @Covers("176:AC-1")
    @ParameterizedTest
    @CsvSource({"-5, WEEKDAYS", "3, MONTHLY"})
    void 종료한_처방을_다시_활성화하면_진행_중이고_종료한_시각이_없으며_시작일이_다음_날이고_나머지는_그대로다(long daysFromToday, RepeatType repeatType) {
        var rule = new RepeatRule(repeatType, List.of(DayOfWeek.MONDAY), null, null, 15);
        var prescription = Prescription.prescribe(
            7L,
            3L,
            rule,
            List.of(EIGHT_ONE),
            TODAY.plusDays(daysFromToday),
            null,
            TODAY.minusDays(5)
        );
        prescription.end(TODAY.atStartOfDay());

        prescription.reactivate(TODAY);

        assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ACTIVE);
        assertThat(prescription.getEndedAt()).isNull();
        assertThat(prescription.getStartDate()).isEqualTo(TODAY.plusDays(1));
        assertThat(prescription.getPetId()).isEqualTo(7L);
        assertThat(prescription.getMedicineId()).isEqualTo(3L);
        assertThat(prescription.getRepeatRule()).isEqualTo(rule);
    }

    @Covers({"176:AC-2", "R-MED-25"})
    @Test
    void 끝나는_날이_오늘인_처방을_다시_활성화하면_끝나는_날이_없어진다() {
        var prescription = endedWithEndDate(TODAY);

        prescription.reactivate(TODAY);

        assertThat(prescription.getEndDate()).isNull();
    }

    @Covers({"176:AC-3", "R-MED-25"})
    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {1, 2})
    void 끝나는_날이_없거나_내일이거나_모레인_처방을_다시_활성화하면_끝나는_날이_그대로다(Long daysFromToday) {
        var endDate = daysFromToday == null ? null : TODAY.plusDays(daysFromToday);
        var prescription = endedWithEndDate(endDate);

        prescription.reactivate(TODAY);

        assertThat(prescription.getEndDate()).isEqualTo(endDate);
    }

    @Covers("176:AC-4")
    @Test
    void 며칠마다의_처방을_다시_활성화하면_날수는_그대로이고_기준일이_다음_날이다() {
        var startDate = TODAY.minusDays(5);
        var rule = new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, startDate, null);
        var prescription = Prescription.prescribe(7L, 3L, rule, List.of(EIGHT_ONE), startDate, null, startDate);
        prescription.end(TODAY.atStartOfDay());

        prescription.reactivate(TODAY);

        assertThat(prescription.getRepeatRule()).isEqualTo(
            new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, TODAY.plusDays(1), null)
        );
    }

    @Covers({"161:AC-10", "161:AC-11", "R-MED-26"})
    @ParameterizedTest
    @CsvSource({"-1, false", "0, true", "1, true", "4, true", "5, true", "6, false"})
    void 시작일부터_끝나는_날까지가_먹이는_날이다(long daysFromStart, boolean doseDay) {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, TODAY.plusDays(5));

        assertThat(prescription.isDoseDay(TODAY.plusDays(daysFromStart))).isEqualTo(doseDay);
    }

    @Covers({"161:AC-10", "R-MED-26"})
    @Test
    void 끝나는_날이_없으면_시작일_뒤의_날은_먹이는_날이다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);

        assertThat(prescription.isDoseDay(TODAY.plusYears(1))).isTrue();
    }

    @Covers("161:AC-4")
    @Test
    void 시작일이_지나도_반복_일정에_맞지_않는_날은_먹이는_날이_아니다() {
        var rule = new RepeatRule(RepeatType.WEEKDAYS, List.of(TODAY.getDayOfWeek()), null, null, null);
        var prescription = Prescription.prescribe(7L, 3L, rule, List.of(EIGHT_ONE), TODAY, null, TODAY);

        assertThat(prescription.isDoseDay(TODAY.plusDays(1))).isFalse();
    }

    @Covers({"172:AC-1", "R-MED-10"})
    @Test
    void 기록이_있는_처방을_삭제하면_거절하고_삭제_상태가_되지_않는다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);

        assertRejected(
            () -> prescription.delete(true, TODAY.atTime(9, 0)),
            ErrorCode.PRESCRIPTION_HAS_RECORDS
        );
        assertThat(prescription.isDeleted()).isFalse();
    }

    @Covers({"172:AC-2", "R-MED-10"})
    @Test
    void 기록이_없는_처방을_삭제하면_삭제_상태가_된다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);

        prescription.delete(false, TODAY.atTime(9, 0));

        assertThat(prescription.isDeleted()).isTrue();
    }

    private Prescription endedWithEndDate(LocalDate endDate) {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY.minusDays(5), endDate, TODAY.minusDays(5));
        prescription.end(TODAY.atStartOfDay());
        return prescription;
    }

    private Prescription prescribeWith(List<DoseTime> doseTimes, LocalDate startDate, LocalDate endDate) {
        return Prescription.prescribe(7L, 3L, DAILY, doseTimes, startDate, endDate, TODAY);
    }

    private Prescription prescribeWith(
        List<DoseTime> doseTimes,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate prescribedOn
    ) {
        return Prescription.prescribe(7L, 3L, DAILY, doseTimes, startDate, endDate, prescribedOn);
    }

}
