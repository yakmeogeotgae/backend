package com.yakmeogeotgae.family.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class FamilyNameTest {

    @Covers({"58:AC-2", "R-FAMILY-6"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "  본가  |본가",
        "우리   가족|우리 가족",
        "  우리   가족  |우리 가족",
        "우리 가족|우리 가족"
    })
    void 앞뒤의_공백은_지우고_글자_사이의_연속한_공백은_한_칸으로_줄여_저장한다(String input, String expected) {
        assertThat(new FamilyName(input).value()).isEqualTo(expected);
    }

    @Covers({"58:AC-3", "R-FAMILY-6"})
    @ParameterizedTest
    @ValueSource(strings = {"집", "본가", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 공백을_지우고_줄인_뒤_1자_이상_30자_이하면_받는다(String input) {
        assertThat(new FamilyName(input).value()).isEqualTo(input);
    }

    @Covers({"58:AC-3", "R-FAMILY-6"})
    @Test
    void 공백을_줄인_뒤_30자이면_줄이기_전의_길이가_30자를_넘어도_받는다() {
        String input = "  " + "가".repeat(14) + "   " + "나".repeat(15) + "  ";

        assertThat(new FamilyName(input).value()).hasSize(30);
    }

    @Covers({"58:AC-3", "R-FAMILY-6"})
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 이름이_없거나_공백만_입력하거나_공백을_지운_뒤_31자_이상이면_거절한다(String input) {
        assertRejected(input);
    }

    @Covers({"58:AC-4", "R-FAMILY-6"})
    @ParameterizedTest
    @ValueSource(strings = {"Home2", "ABC", "콩이네 2호"})
    void 완성된_한글과_영문과_숫자와_글자_사이의_띄어쓰기는_받는다(String input) {
        assertThat(new FamilyName(input).value()).isEqualTo(input);
    }

    @Covers({"58:AC-4", "R-FAMILY-6"})
    @ParameterizedTest
    @ValueSource(strings = {
        "ㅋㅋ",
        "ㅏ",
        "우리집!",
        "우리_집",
        "우리집🐶",
        "漢字",
        "ひらがな",
        "カタカナ",
        // "한"을 초성, 중성, 종성으로 나눈 형태
        "한",
        // 보이지 않는 문자
        "우리​집",
        "우리 집",
        "우리　집",
        "우리\t집",
        "우리\n집",
        "\t우리집"
    })
    void 완성된_한글_영문_숫자가_아닌_문자가_있으면_거절한다(String input) {
        assertRejected(input);
    }

    private void assertRejected(String input) {
        assertThatThrownBy(() -> new FamilyName(input)).isInstanceOfSatisfying(CustomException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
            assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly("name");
            assertThat(e.getErrors().getFirst().reason()).isNotBlank();
        });
    }

}
