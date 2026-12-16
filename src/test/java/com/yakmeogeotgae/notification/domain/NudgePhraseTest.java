package com.yakmeogeotgae.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NudgePhraseTest {

    @Covers({"196:AC-3", "R-NOTI-6"})
    @ParameterizedTest
    @CsvSource(textBlock = """
        TIME_TO_GIVE,    약 먹일 시간이에요
        TAKE_CARE,       콩이 약 챙겨 주세요
        RECORD_IF_GIVEN, 먹였으면 기록해 주세요
        """)
    void 문구를_고르면_정한_글이_되고_챙겨_달라는_문구에만_반려동물의_이름이_있다(NudgePhrase phrase, String expected) {
        assertThat(phrase.textFor("콩이")).isEqualTo(expected);
    }

}
