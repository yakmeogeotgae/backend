package com.yakmeogeotgae.medication.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import java.math.BigDecimal;
import java.time.LocalTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DoseTimeTest {

    private static final LocalTime EIGHT = LocalTime.of(8, 0);

    @Covers({"123:AC-6", "R-MED-4"})
    @ParameterizedTest
    @ValueSource(strings = {"0.1", "0.5", "999.9"})
    void 양이_0보다_크고_소수_첫째_자리까지이고_999점9_이하이면_받는다(String amount) {
        var doseTime = new DoseTime(EIGHT, new BigDecimal(amount));

        assertThat(doseTime.time()).isEqualTo(EIGHT);
        assertThat(doseTime.amount()).isEqualByComparingTo(amount);
    }

    @Covers({"123:AC-6", "R-MED-4"})
    @ParameterizedTest
    @ValueSource(strings = {"0", "0.25", "1000.0"})
    void 양이_0이거나_소수_둘째_자리가_있거나_999점9보다_크면_거절한다(String amount) {
        assertThatThrownBy(() -> new DoseTime(EIGHT, new BigDecimal(amount)))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
                assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly("amount");
                assertThat(e.getErrors().getFirst().reason()).isNotBlank();
            });
    }

}
