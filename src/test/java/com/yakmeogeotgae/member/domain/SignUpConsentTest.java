package com.yakmeogeotgae.member.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SignUpConsentTest {

    @Covers({"15:AC-6", "R-MEMBER-1"})
    @Test
    void 약관과_개인정보_수집에_동의하고_만_14세_이상을_확인하면_가입_동의가_된다() {
        assertThatCode(() -> new SignUpConsent(true, true, true)).doesNotThrowAnyException();
    }

    @Covers({"15:AC-6", "R-MEMBER-1"})
    @ParameterizedTest
    @CsvSource({
        "false, true,  true,  termsAgreed",
        "true,  false, true,  privacyAgreed",
        "true,  true,  false, ageConfirmed"
    })
    void 동의하지_않은_항목이_하나라도_있으면_그_항목을_밝혀_거절한다(
        boolean terms,
        boolean privacy,
        boolean age,
        String field
    ) {
        assertThatThrownBy(() -> new SignUpConsent(terms, privacy, age))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
                assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly(field);
            });
    }

}
