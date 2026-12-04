package com.yakmeogeotgae.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** 실제 소스의 검사. 규칙이 어기는 코드를 찾는지는 {@link SourceRulesTest}가 확인한다. */
class SourceTest {

    private static final Path SOURCES = Path.of("src");

    @Covers("83:AC-11")
    @Test
    void 테스트_코드_밖에서는_var를_쓰지_않는다() {
        assertThat(SourceRules.varUses(SourceRules.read(SOURCES))).isEmpty();
    }

    @Covers("83:AC-11")
    @Test
    void 값을_넣는_빌더와_Fixture의_체이닝은_호출마다_줄을_나눈다() {
        assertThat(SourceRules.unbrokenChains(SourceRules.read(SOURCES))).isEmpty();
    }

}
