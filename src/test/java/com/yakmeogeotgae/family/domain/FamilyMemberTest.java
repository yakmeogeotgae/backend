package com.yakmeogeotgae.family.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class FamilyMemberTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 10, 0);

    @Covers({"62:AC-1", "R-FAMILY-3", "R-FAMILY-10"})
    @Test
    void 구성원을_내보내면_구성원이_아니게_되고_차단되며_안내가_남는다() {
        var member = FamilyMember.join(1L, 7L);

        member.remove(NOW);

        assertThat(member.isDeleted()).isTrue();
        assertThat(member.getDeletedAt()).isEqualTo(NOW);
        assertThat(member.isBanned()).isTrue();
        assertThat(member.isRemovalNoticePending()).isTrue();
    }

    @Covers({"62:AC-6", "R-FAMILY-3"})
    @Test
    void 차단된_구성원_기록이_다시_참여하면_거절하고_기록은_그대로다() {
        var member = removedMember();

        assertThatThrownBy(member::rejoin)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FAMILY_BANNED)
            );
        assertThat(member.isDeleted()).isTrue();
        assertThat(member.isBanned()).isTrue();
        assertThat(member.isRemovalNoticePending()).isTrue();
    }

    @Covers({"62:AC-9", "62:AC-14", "R-FAMILY-10"})
    @Test
    void 차단을_풀면_차단만_없어지고_구성원이_아닌_채로_안내가_남는다() {
        var member = removedMember();

        member.unban();

        assertThat(member.isBanned()).isFalse();
        assertThat(member.isDeleted()).isTrue();
        assertThat(member.isRemovalNoticePending()).isTrue();
    }

    @Covers({"62:AC-11", "62:AC-17", "R-FAMILY-10"})
    @Test
    void 차단이_풀린_기록이_다시_참여하면_구성원이_되고_안내가_없어진다() {
        var member = removedMember();
        member.unban();

        member.rejoin();

        assertThat(member.isActive()).isTrue();
        assertThat(member.getDeletedAt()).isNull();
        assertThat(member.isRemovalNoticePending()).isFalse();
    }

    @Covers({"62:AC-15", "R-FAMILY-10"})
    @Test
    void 내보내짐_안내를_확인하면_안내만_없어지고_차단은_남는다() {
        var member = removedMember();

        member.confirmRemovalNotice();

        assertThat(member.isRemovalNoticePending()).isFalse();
        assertThat(member.isBanned()).isTrue();
        assertThat(member.isDeleted()).isTrue();
    }

    @Covers({"62:AC-18", "R-FAMILY-3", "R-FAMILY-10"})
    @Test
    void 다시_참여한_구성원을_다시_내보내면_다시_차단되고_안내가_다시_생긴다() {
        var member = removedMember();
        member.unban();
        member.rejoin();

        member.remove(NOW.plusDays(1));

        assertThat(member.isDeleted()).isTrue();
        assertThat(member.isBanned()).isTrue();
        assertThat(member.isRemovalNoticePending()).isTrue();
    }

    private FamilyMember removedMember() {
        var member = FamilyMember.join(1L, 7L);
        member.remove(NOW);

        return member;
    }

}
