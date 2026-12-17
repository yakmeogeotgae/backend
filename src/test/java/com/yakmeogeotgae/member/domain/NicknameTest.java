package com.yakmeogeotgae.member.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class NicknameTest {

    @Covers({"15:AC-2", "18:AC-4", "R-MEMBER-2"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "'  누나  '|누나",
        "콩이   누나|콩이 누나"
    })
    void 앞뒤의_공백은_지우고_글자_사이의_연속한_공백은_한_칸으로_줄여_저장한다(String input, String expected) {
        assertThat(new Nickname(input).value()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"   ", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 공백뿐이거나_31자이면_거절하고_1자이거나_공백을_줄여_30자이면_받는다(String rejected) {
        var spaced = "  " + "가".repeat(14) + "   " + "나".repeat(15) + "  ";

        assertRejectedField(() -> new Nickname(rejected), "nickname");

        assertThat(new Nickname("누").value()).isEqualTo("누");
        assertThat(new Nickname(spaced).value()).hasSize(30);
    }

    @Test
    void 완성된_한글과_영문과_숫자와_글자_사이의_띄어쓰기는_받는다() {
        var input = "콩이 Bori 2";

        assertThat(new Nickname(input).value()).isEqualTo(input);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "ㅋㅋ",
        "누나!",
        // "한"을 초성, 중성, 종성으로 나눈 형태
        "한",
        "\t누나"
    })
    void 완성된_한글_영문_숫자가_아닌_문자가_있으면_거절한다(String input) {
        assertRejectedField(() -> new Nickname(input), "nickname");
    }

}
