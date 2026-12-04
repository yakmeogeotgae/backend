package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.util.Random;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class InviteCodeGeneratorTest {

    private static final long SEED = 20261204L;

    @Covers("60:AC-1")
    @Test
    void 만든_코드는_영문_대문자와_숫자로_된_6자리다() {
        InviteCodeGenerator generator = new InviteCodeGenerator(new Random(SEED));

        assertThat(Stream.generate(generator::generate).limit(1000))
            .allSatisfy(code -> assertThat(code).matches("[A-Z0-9]{6}"));
    }

    @Covers("60:AC-1")
    @Test
    void 만든_코드에는_영문_대문자와_숫자가_모두_쓰인다() {
        InviteCodeGenerator generator = new InviteCodeGenerator(new Random(SEED));

        String codes = String.join("", Stream.generate(generator::generate).limit(1000).toList());

        assertThat(codes.chars().distinct().count()).isEqualTo(36);
    }

}
