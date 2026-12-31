package com.yakmeogeotgae.family.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class FamilyNameTest {

    @Covers({"58:AC-2", "R-FAMILY-6"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "'  본가  '|본가",
        "우리   가족|우리 가족"
    })
    void 앞뒤의_공백은_지우고_글자_사이의_연속한_공백은_한_칸으로_줄여_저장한다(String input, String expected) {
        assertThat(new FamilyName(input).value()).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"   ", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 이름이_없거나_공백뿐이거나_31자이면_거절하고_1자이거나_공백을_줄여_30자이면_받는다(String rejected) {
        var spaced = "  " + "가".repeat(14) + "   " + "나".repeat(15) + "  ";

        assertRejectedField(() -> new FamilyName(rejected), "name");

        assertThat(new FamilyName("집").value()).isEqualTo("집");
        assertThat(new FamilyName(spaced).value()).hasSize(30);
    }

    @Test
    void 완성된_한글과_영문과_숫자와_글자_사이의_띄어쓰기는_받는다() {
        var input = "콩이 Bori 2";

        assertThat(new FamilyName(input).value()).isEqualTo(input);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "ㅋㅋ",
        "우리집!",
        // "한"을 초성, 중성, 종성으로 나눈 형태
        "한",
        "\t우리집"
    })
    void 완성된_한글_영문_숫자가_아닌_문자가_있으면_거절한다(String input) {
        assertRejectedField(() -> new FamilyName(input), "name");
    }

}
