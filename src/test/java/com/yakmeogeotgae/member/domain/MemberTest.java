package com.yakmeogeotgae.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.shared.Covers;
import java.time.LocalDateTime;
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

    @Covers("18:AC-2")
    @Test
    void 닉네임을_바꾸면_닉네임만_새_값이_되고_프로필_아이콘은_그대로다() {
        Member member = member();

        member.changeNickname(new Nickname("누나"));

        assertThat(member.getNickname().value()).isEqualTo("누나");
        assertThat(member.getProfileIcon()).isEqualTo(ProfileIcon.ICON_2);
    }

    @Covers("18:AC-2")
    @Test
    void 프로필_아이콘을_바꾸면_아이콘만_새_값이_되고_닉네임은_그대로다() {
        Member member = member();

        member.changeProfileIcon(ProfileIcon.ICON_3);

        assertThat(member.getProfileIcon()).isEqualTo(ProfileIcon.ICON_3);
        assertThat(member.getNickname().value()).isEqualTo("콩이 누나");
    }

    @Covers("18:AC-3")
    @Test
    void 지금과_같은_닉네임과_프로필_아이콘으로_바꿔도_그대로다() {
        Member member = member();

        member.changeNickname(new Nickname("콩이 누나"));
        member.changeProfileIcon(ProfileIcon.ICON_2);

        assertThat(member.getNickname().value()).isEqualTo("콩이 누나");
        assertThat(member.getProfileIcon()).isEqualTo(ProfileIcon.ICON_2);
    }

    @Covers({"20:AC-1", "R-MEMBER-4"})
    @Test
    void 탈퇴하면_닉네임과_프로필_아이콘이_남지_않고_탈퇴한_시각이_남는다() {
        Member member = member();
        LocalDateTime now = LocalDateTime.of(2026, 12, 3, 9, 0);

        member.withdraw(now);

        assertThat(member.getNickname()).isNull();
        assertThat(member.getProfileIcon()).isNull();
        assertThat(member.isDeleted()).isTrue();
        assertThat(member.getDeletedAt()).isEqualTo(now);
    }

    // 정보 변경 테스트는 바꾸지 않은 값이 이 값 그대로인지 확인한다.
    private Member member() {
        return MemberFixture.member()
            .nickname("콩이 누나")
            .profileIcon(ProfileIcon.ICON_2)
            .create();
    }

}
