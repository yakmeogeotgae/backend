package com.yakmeogeotgae.medication.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MedicineNameTest {

    @Test
    void 숫자와_기호가_있는_이름은_보낸_그대로_받는다() {
        var input = "넥스가드(L) 1/2";

        assertThat(new MedicineName(input).value()).isEqualTo(input);
    }

    @Covers({"121:AC-4", "R-MED-2"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "'  아포퀠  '|아포퀠",
        "아포퀠   5.4mg|아포퀠 5.4mg"
    })
    void 앞뒤의_공백은_지우고_글자_사이의_연속한_공백은_한_칸으로_줄여_저장한다(String input, String expected) {
        assertThat(new MedicineName(input).value()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"0, 1", "31, 30"})
    void 공백을_정리한_뒤_0자이거나_31자이면_거절하고_1자이거나_30자이면_받는다(int rejected, int accepted) {
        assertRejectedField(() -> new MedicineName(" " + "가".repeat(rejected) + " "), "name");

        var name = "가".repeat(accepted);
        assertThat(new MedicineName(" " + name + " ").value()).isEqualTo(name);
    }

    @Test
    void 줄바꿈_같은_제어_문자가_있으면_거절한다() {
        assertRejectedField(() -> new MedicineName("아포퀠\n5.4mg"), "name");
    }

}
