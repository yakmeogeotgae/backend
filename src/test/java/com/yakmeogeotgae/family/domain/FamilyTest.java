package com.yakmeogeotgae.family.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class FamilyTest {

    private static final Long CREATOR_ID = 7L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 10, 0);

    @Covers({"58:AC-1", "58:AC-8", "R-FAMILY-1"})
    @Test
    void 가족을_만들면_받은_이름의_가족이_되고_만든_회원만_가족장이다() {
        FamilyName name = new FamilyName("우리 가족");

        Family family = Family.create(name, CREATOR_ID);

        assertThat(family.getName()).isEqualTo(name);
        assertThat(family.isLeader(CREATOR_ID)).isTrue();
        assertThat(family.isLeader(8L)).isFalse();
    }

    @Covers("64:AC-1")
    @Test
    void 이름을_바꾸면_새_이름의_가족이_된다() {
        var family = family();

        family.rename(new FamilyName("본가"));

        assertThat(family.getName()).isEqualTo(new FamilyName("본가"));
    }

    @Covers("64:AC-5")
    @Test
    void 구성원이_가족장뿐인_가족을_삭제하면_가족과_가족장의_구성원이_삭제_상태가_된다() {
        var family = family();
        var leader = member(CREATOR_ID);

        family.delete(List.of(leader), NOW);

        assertThat(family.isDeleted()).isTrue();
        assertThat(family.getDeletedAt()).isEqualTo(NOW);
        assertThat(leader.isDeleted()).isTrue();
        assertThat(leader.getDeletedAt()).isEqualTo(NOW);
    }

    @Covers({"64:AC-6", "R-FAMILY-7"})
    @Test
    void 다른_구성원이_있는_가족은_삭제하지_못한다() {
        var family = family();
        var members = List.of(member(CREATOR_ID), member(8L));

        assertThatThrownBy(() -> family.delete(members, NOW))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FAMILY_HAS_OTHER_MEMBERS)
            );
        assertThat(family.isDeleted()).isFalse();
        assertThat(members).noneMatch(FamilyMember::isDeleted);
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

    private FamilyMember member(Long memberId) {
        return FamilyMember.join(1L, memberId);
    }

    private Family family() {
        return FamilyFixture.family()
            .leaderId(CREATOR_ID)
            .create();
    }

}
