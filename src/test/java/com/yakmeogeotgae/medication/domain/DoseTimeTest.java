package com.yakmeogeotgae.medication.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DoseTimeTest {

    private static final LocalTime EIGHT = LocalTime.of(8, 0);

    @ParameterizedTest
    @CsvSource({"0, 0.1", "0.25, 0.2", "1000.0, 999.9"})
    void 양이_0이거나_소수_둘째_자리가_있거나_999점9보다_크면_거절하고_그_안이면_받는다(BigDecimal rejected, BigDecimal accepted) {
        assertRejectedField(() -> new DoseTime(EIGHT, rejected), "amount");

        var doseTime = new DoseTime(EIGHT, accepted);
        assertThat(doseTime.amount()).isEqualByComparingTo(accepted);
    }

}
