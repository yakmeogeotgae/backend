package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;

class TokenHasherTest {

    @Covers("15:AC-18")
    @Test
    void 토큰의_해시는_SHA_256의_소문자_16진수_64자다() {
        // SHA-256("abc")의 표준 시험값(FIPS 180-2)
        assertThat(TokenHasher.hash("abc"))
            .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

}
