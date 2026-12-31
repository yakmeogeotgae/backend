package com.yakmeogeotgae.medication.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PrescriptionTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    private static final RepeatRule DAILY = new RepeatRule(RepeatType.DAILY, null, null, null, null);

    private static final DoseTime EIGHT_ONE = new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE);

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

    @Test
    void 복용_시각이_11개이면_거절하고_10개이면_받는다() {
        assertRejectedField(() -> prescribeWith(doseTimesOf(11), TODAY, null), "doseTimes");

        assertThatCode(() -> prescribeWith(doseTimesOf(10), TODAY, null)).doesNotThrowAnyException();
    }

    @Test
    void 시작일이_어제이면_거절하고_오늘이면_받는다() {
        assertRejectedField(() -> prescribeWith(List.of(EIGHT_ONE), TODAY.minusDays(1), null), "startDate");

        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);
        assertThat(prescription.getStartDate()).isEqualTo(TODAY);
    }

    @Test
    void 끝나는_날이_시작일의_전날이면_거절하고_시작일과_같으면_받는다() {
        var startDate = TODAY.plusDays(3);

        assertRejectedField(() -> prescribeWith(List.of(EIGHT_ONE), startDate, startDate.minusDays(1)), "endDate");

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

    @Test
    void 끝나는_날을_어제로_수정하면_거절해_처방이_바뀌지_않고_오늘로_수정하면_받는다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY.minusDays(5), null, TODAY.minusDays(5));
        var rule = new RepeatRule(RepeatType.MONTHLY, null, null, null, 15);

        assertRejectedField(() -> prescription.update(rule, List.of(EIGHT_ONE), TODAY.minusDays(1), TODAY), "endDate");
        assertThat(prescription.getRepeatRule()).isEqualTo(DAILY);
        assertThat(prescription.getEndDate()).isNull();

        prescription.update(rule, List.of(EIGHT_ONE), TODAY, TODAY);
        assertThat(prescription.getEndDate()).isEqualTo(TODAY);
    }

    @Test
    void 시작_전_처방의_끝나는_날을_시작일의_전날로_수정하면_거절하고_시작일로_수정하면_받는다() {
        var startDate = TODAY.plusDays(3);
        var prescription = prescribeWith(List.of(EIGHT_ONE), startDate, null);

        assertRejectedField(
            () -> prescription.update(DAILY, List.of(EIGHT_ONE), startDate.minusDays(1), TODAY),
            "endDate"
        );

        prescription.update(DAILY, List.of(EIGHT_ONE), startDate, TODAY);
        assertThat(prescription.getEndDate()).isEqualTo(startDate);
    }

    @Test
    void 기준일이_오늘인_며칠마다로_수정하면_거절하고_내일이면_받는다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);
        var fromToday = new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, TODAY, null);
        var fromTomorrow = new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, TODAY.plusDays(1), null);

        assertRejectedField(() -> prescription.update(fromToday, List.of(EIGHT_ONE), null, TODAY), "nextDoseDate");

        prescription.update(fromTomorrow, List.of(EIGHT_ONE), null, TODAY);
        assertThat(prescription.getRepeatRule()).isEqualTo(fromTomorrow);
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

    @Test
    void 건_처방은_진행_중이고_종료하면_진행_중이_아니다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);

        assertThat(prescription.isInProgress()).isTrue();

        prescription.end(TODAY.atStartOfDay());
        assertThat(prescription.isInProgress()).isFalse();
    }

    @Test
    void 종료한_처방을_다시_활성화하면_진행_중이고_종료한_시각이_없으며_시작일이_다음_날이고_나머지는_그대로다() {
        var startDate = TODAY.minusDays(5);
        var rule = new RepeatRule(RepeatType.WEEKDAYS, List.of(DayOfWeek.MONDAY), null, null, null);
        var prescription = Prescription.prescribe(7L, 3L, rule, List.of(EIGHT_ONE), startDate, null, startDate);
        prescription.end(TODAY.atStartOfDay());

        prescription.reactivate(TODAY);

        assertThat(prescription.getProgressStatus()).isEqualTo(PrescriptionProgressStatus.ACTIVE);
        assertThat(prescription.getEndedAt()).isNull();
        assertThat(prescription.getStartDate()).isEqualTo(TODAY.plusDays(1));
        assertThat(prescription.getPetId()).isEqualTo(7L);
        assertThat(prescription.getMedicineId()).isEqualTo(3L);
        assertThat(prescription.getRepeatRule()).isEqualTo(rule);
    }

    @ParameterizedTest
    @CsvSource({"2026-12-08,", "2026-12-09, 2026-12-09", ","})
    void 다시_활성화하면_오늘인_끝나는_날은_없어지고_내일이거나_없던_끝나는_날은_그대로다(LocalDate endDate, LocalDate expected) {
        var prescription = endedWithEndDate(endDate);

        prescription.reactivate(TODAY);

        assertThat(prescription.getEndDate()).isEqualTo(expected);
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

    @ParameterizedTest
    @CsvSource({"-1, false", "0, true", "5, true", "6, false"})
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

    private List<DoseTime> doseTimesOf(int count) {
        return IntStream.range(0, count)
            .mapToObj(hour -> new DoseTime(LocalTime.of(hour, 0), BigDecimal.ONE))
            .toList();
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
