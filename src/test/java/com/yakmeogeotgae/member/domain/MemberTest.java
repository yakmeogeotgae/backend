package com.yakmeogeotgae.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import org.junit.jupiter.api.Test;

class MemberTest {

    @Covers({"15:AC-1", "R-MEMBER-1"})
    @Test
    void 가입_동의를_마치고_닉네임과_아이콘을_정하면_회원이_된다() {
        Member member = Member.signUp(
            new Nickname("콩이 누나"),
            ProfileIcon.ICON_2,
            new SignUpConsent(true, true, true)
        );

        assertThat(member.getNickname().value()).isEqualTo("콩이 누나");
        assertThat(member.getProfileIcon()).isEqualTo(ProfileIcon.ICON_2);
    }

}
