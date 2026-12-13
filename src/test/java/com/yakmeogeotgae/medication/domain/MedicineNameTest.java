package com.yakmeogeotgae.medication.domain;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MedicineNameTest {

    @Covers({"121:AC-3", "R-MED-2"})
    @ParameterizedTest
    @ValueSource(strings = {"아포퀠 5.4mg", "넥스가드(L) 1/2", "콩"})
    void 숫자와_기호가_있는_이름은_보낸_그대로_받는다(String input) {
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

    @Covers({"121:AC-5", "R-MED-2"})
    @ParameterizedTest
    @ValueSource(strings = {"가", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 공백을_정리한_뒤_1자_이상_30자_이하면_받는다(String input) {
        assertThat(new MedicineName(input).value()).isEqualTo(input);
    }

    @Covers({"121:AC-5", "R-MED-2"})
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 공백을_정리한_뒤_0자이거나_31자_이상이면_거절한다(String input) {
        assertRejectedField(() -> new MedicineName(input), "name");
    }

    @Covers({"121:AC-5", "R-MED-2"})
    @ParameterizedTest
    @ValueSource(strings = {"아포퀠\n5.4mg", "아포퀠\t5.4mg"})
    void 줄바꿈이나_탭_같은_제어_문자가_있으면_거절한다(String input) {
        assertRejectedField(() -> new MedicineName(input), "name");
    }

}
