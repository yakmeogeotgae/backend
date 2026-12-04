package com.yakmeogeotgae.family.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;

class FamilyTest {

    private static final Long CREATOR_ID = 7L;

    @Covers({"58:AC-1", "R-FAMILY-1"})
    @Test
    void 가족을_만들면_받은_이름의_가족이_되고_만든_회원이_가족장이_된다() {
        FamilyName name = new FamilyName("우리 가족");

        Family family = Family.create(name, CREATOR_ID);

        assertThat(family.getName()).isEqualTo(name);
        assertThat(family.isLeader(CREATOR_ID)).isTrue();
    }

    @Covers({"58:AC-8", "R-FAMILY-1"})
    @Test
    void 가족을_만들지_않은_회원은_가족장이_아니다() {
        Family family = Family.create(new FamilyName("우리 가족"), CREATOR_ID);

        assertThat(family.isLeader(8L)).isFalse();
    }

}
