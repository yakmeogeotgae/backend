package com.yakmeogeotgae.family.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import org.junit.jupiter.api.Test;

class FamilyTest {

    private static final Long CREATOR_ID = 7L;

    @Covers({"58:AC-1", "58:AC-8", "R-FAMILY-1"})
    @Test
    void 가족을_만들면_받은_이름의_가족이_되고_만든_회원만_가족장이다() {
        FamilyName name = new FamilyName("우리 가족");

        Family family = Family.create(name, CREATOR_ID);

        assertThat(family.getName()).isEqualTo(name);
        assertThat(family.isLeader(CREATOR_ID)).isTrue();
        assertThat(family.isLeader(8L)).isFalse();
    }

    @Covers({"62:AC-2", "R-FAMILY-1"})
    @Test
    void 가족장을_내보낼_대상으로_받으면_충돌로_거절한다() {
        Family family = Family.create(new FamilyName("우리 가족"), CREATOR_ID);

        assertThatThrownBy(() -> family.validateRemovable(CREATOR_ID))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_CONFLICT)
            );
    }

}
