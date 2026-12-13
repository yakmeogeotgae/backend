package com.yakmeogeotgae.medication.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PrescriptionTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);
    private static final RepeatRule DAILY = new RepeatRule(RepeatType.DAILY, null, null, null);
    private static final DoseTime EIGHT_ONE = new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE);

    @Covers("123:AC-1")
    @Test
    void 처방을_걸면_받은_반려동물과_약과_반복_일정과_시작일과_끝나는_날을_가진다() {
        var rule = new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, null);

        var prescription = Prescription.prescribe(
            7L,
            3L,
            rule,
            List.of(EIGHT_ONE),
            TODAY,
            LocalDate.of(2026, 12, 31),
            TODAY
        );

        assertThat(prescription.getPetId()).isEqualTo(7L);
        assertThat(prescription.getMedicineId()).isEqualTo(3L);
        assertThat(prescription.getRepeatRule()).isEqualTo(rule);
        assertThat(prescription.getStartDate()).isEqualTo(TODAY);
        assertThat(prescription.getEndDate()).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Covers("123:AC-8")
    @Test
    void 끝나는_날_없이_처방을_걸면_끝나는_날이_없다() {
        var prescription = prescribeWith(List.of(EIGHT_ONE), TODAY, null);

        assertThat(prescription.getEndDate()).isNull();
    }

    @Covers({"123:AC-15", "R-MED-5"})
    @Test
    void 복용_시각이_비었으면_거절한다() {
        assertRejected(() -> prescribeWith(List.of(), TODAY, null), "doseTimes");
    }

    @Covers({"123:AC-5", "R-MED-5"})
    @Test
    void 같은_복용_시각을_두_번_넣으면_양이_달라도_거절한다() {
        var duplicated = new DoseTime(LocalTime.of(8, 0), new BigDecimal("0.5"));

        assertRejected(() -> prescribeWith(List.of(EIGHT_ONE, duplicated), TODAY, null), "doseTimes");
    }

    @Covers({"123:AC-7", "R-MED-19"})
    @Test
    void 시작일이_어제이면_거절한다() {
        assertRejected(() -> prescribeWith(List.of(EIGHT_ONE), TODAY.minusDays(1), null), "startDate");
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

        assertRejected(() -> prescribeWith(List.of(EIGHT_ONE), startDate, startDate.minusDays(1)), "endDate");
    }

    @Covers({"123:AC-9", "R-MED-20"})
    @Test
    void 끝나는_날이_시작일과_같으면_받는다() {
        var startDate = TODAY.plusDays(3);

        var prescription = prescribeWith(List.of(EIGHT_ONE), startDate, startDate);

        assertThat(prescription.getEndDate()).isEqualTo(startDate);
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

    private Prescription prescribeWith(List<DoseTime> doseTimes, LocalDate startDate, LocalDate endDate) {
        return Prescription.prescribe(7L, 3L, DAILY, doseTimes, startDate, endDate, TODAY);
    }

    private void assertRejected(ThrowingCallable call, String field) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CustomException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
            assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly(field);
            assertThat(e.getErrors().getFirst().reason()).isNotBlank();
        });
    }

}
