package com.yakmeogeotgae.member.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SignUpConsentTest {

    @ParameterizedTest
    @CsvSource({
        "false, true,  true,  termsAgreed",
        "true,  false, true,  privacyAgreed",
        "true,  true,  false, ageConfirmed"
    })
    void 동의하지_않은_항목이_하나라도_있으면_그_항목을_밝혀_거절하고_모두_동의하면_받는다(
        boolean terms,
        boolean privacy,
        boolean age,
        String field
    ) {
        assertRejectedField(() -> new SignUpConsent(terms, privacy, age), field);

        assertThatCode(() -> new SignUpConsent(true, true, true)).doesNotThrowAnyException();
    }

}
