package com.yakmeogeotgae.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SocialProviderTest {

    @Covers("15:AC-8")
    @Test
    void 카카오는_지원하는_제공자다() {
        assertThat(SocialProvider.from("KAKAO")).isEqualTo(SocialProvider.KAKAO);
    }

    @Covers("15:AC-8")
    @ParameterizedTest
    @ValueSource(strings = {"APPLE", "kakao", "", " KAKAO"})
    void 카카오가_아닌_제공자는_거절한다(String code) {
        assertThatThrownBy(() -> SocialProvider.from(code)).isInstanceOfSatisfying(CustomException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
            assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly("provider");
        });
    }

}
