package com.yakmeogeotgae.member.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProfileIconTest {

    @Covers({"15:AC-7", "R-MEMBER-3"})
    @Test
    void 준비된_아이콘의_코드면_그_아이콘을_고른다() {
        assertThat(ProfileIcon.from("ICON_1")).isEqualTo(ProfileIcon.ICON_1);
    }

    @Covers({"15:AC-7", "R-MEMBER-3"})
    @ParameterizedTest
    @ValueSource(strings = {"ICON_4", "icon_1"})
    void 준비된_아이콘의_코드가_아니면_거절한다(String code) {
        assertThatThrownBy(() -> ProfileIcon.from(code)).isInstanceOfSatisfying(CustomException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
            assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly("profileIcon");
        });
    }

}
