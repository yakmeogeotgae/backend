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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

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

    @Covers("65:AC-1")
    @Test
    void 가족장이_아닌_구성원이_빠지면_차단과_안내_없이_그_구성원만_삭제_상태가_된다() {
        var family = family();
        var leader = member(CREATOR_ID);
        var leaving = member(8L);

        family.leave(8L, null, List.of(leader, leaving), NOW);

        assertThat(leaving.getDeletedAt()).isEqualTo(NOW);
        assertThat(leaving.isBanned()).isFalse();
        assertThat(leaving.isRemovalNoticePending()).isFalse();
        assertThat(leader.isDeleted()).isFalse();
        assertThat(family.isDeleted()).isFalse();
        assertThat(family.isLeader(CREATOR_ID)).isTrue();
    }

    @Covers("65:AC-2")
    @Test
    void 혼자인_가족의_가족장이_빠지면_가족과_구성원이_삭제_상태가_된다() {
        var family = family();
        var leader = member(CREATOR_ID);

        family.leave(CREATOR_ID, null, List.of(leader), NOW);

        assertThat(family.getDeletedAt()).isEqualTo(NOW);
        assertThat(leader.getDeletedAt()).isEqualTo(NOW);
    }

    @Covers({"65:AC-3", "R-FAMILY-1"})
    @Test
    void 다른_구성원이_있는_가족의_가족장이_다음_가족장을_골라_빠지면_고른_구성원이_가족장이_된다() {
        var family = family();
        var leader = member(CREATOR_ID);
        var next = member(8L);

        family.leave(CREATOR_ID, 8L, List.of(leader, next), NOW);

        assertThat(family.isLeader(8L)).isTrue();
        assertThat(family.getName()).isEqualTo(new FamilyName("기본 가족"));
        assertThat(family.isDeleted()).isFalse();
        assertThat(leader.getDeletedAt()).isEqualTo(NOW);
        assertThat(next.isDeleted()).isFalse();
    }

    @Covers({"65:AC-5", "R-FAMILY-1"})
    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {7L, 99L})
    void 다른_구성원이_있는_가족의_가족장은_다른_구성원을_고르지_않으면_빠지지_못한다(Long nextLeaderId) {
        var family = family();
        var members = List.of(member(CREATOR_ID), member(8L));

        assertThatThrownBy(() -> family.leave(CREATOR_ID, nextLeaderId, members, NOW))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FAMILY_NEXT_LEADER_REQUIRED)
            );
        assertThat(family.isLeader(CREATOR_ID)).isTrue();
        assertThat(members).noneMatch(FamilyMember::isDeleted);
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
