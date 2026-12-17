package com.yakmeogeotgae.pet.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PetNameTest {

    @Covers({"107:AC-2", "R-PET-3"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "'  보리  '|보리",
        "큰   보리|큰 보리"
    })
    void 앞뒤의_공백은_지우고_글자_사이의_연속한_공백은_한_칸으로_줄여_저장한다(String input, String expected) {
        assertThat(new PetName(input).value()).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"   ", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 이름이_없거나_공백뿐이거나_31자이면_거절하고_1자이거나_공백을_줄여_30자이면_받는다(String rejected) {
        var spaced = "  " + "가".repeat(14) + "   " + "나".repeat(15) + "  ";

        assertRejectedField(() -> new PetName(rejected), "name");

        assertThat(new PetName("콩").value()).isEqualTo("콩");
        assertThat(new PetName(spaced).value()).hasSize(30);
    }

    @Test
    void 완성된_한글과_영문과_숫자와_글자_사이의_띄어쓰기는_받는다() {
        var input = "콩이 Bori 2";

        assertThat(new PetName(input).value()).isEqualTo(input);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "ㅋㅋ",
        "보리!",
        // "한"을 초성, 중성, 종성으로 나눈 형태
        "한",
        "\t보리"
    })
    void 완성된_한글_영문_숫자가_아닌_문자가_있으면_거절한다(String input) {
        assertRejectedField(() -> new PetName(input), "name");
    }

}
