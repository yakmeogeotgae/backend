package com.yakmeogeotgae.member.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class MemberManagerTest {

    private final MemberManager memberManager;
    private final MemberRepository memberRepository;

    @Covers("18:AC-1")
    @Test
    void 닉네임과_프로필_아이콘을_모두_다르게_바꾸면_둘_다_저장된다() {
        var memberId = saveMember();

        memberManager.update(memberId, "누나", ProfileIcon.ICON_3);

        var saved = saved(memberId);
        assertThat(saved.getNickname().value()).isEqualTo("누나");
        assertThat(saved.getProfileIcon()).isEqualTo(ProfileIcon.ICON_3);
    }

    @Covers("18:AC-9")
    @Test
    void 닉네임이_규칙에_어긋나면_거절하고_프로필_아이콘도_바뀌지_않는다() {
        var memberId = saveMember();

        assertThatThrownBy(() -> memberManager.update(memberId, "누나!", ProfileIcon.ICON_3))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED)
            );

        var saved = saved(memberId);
        assertThat(saved.getNickname().value()).isEqualTo("콩이 누나");
        assertThat(saved.getProfileIcon()).isEqualTo(ProfileIcon.ICON_1);
    }

    @Covers({"18:AC-10", "20:AC-5"})
    @Test
    void 탈퇴한_회원의_정보를_바꾸면_리소스를_찾을_수_없다고_거절한다() {
        var memberId = saveMember();
        memberManager.withdraw(memberId);

        assertThatThrownBy(() -> memberManager.update(memberId, "누나", ProfileIcon.ICON_3))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname("콩이 누나")
                .profileIcon(ProfileIcon.ICON_1)
                .create()
        ).getId();
    }

    private Member saved(Long memberId) {
        return memberRepository.findById(memberId).orElseThrow();
    }

}
