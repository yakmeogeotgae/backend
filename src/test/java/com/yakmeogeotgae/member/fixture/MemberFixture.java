package com.yakmeogeotgae.member.fixture;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.domain.SignUpConsent;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import org.springframework.test.util.ReflectionTestUtils;

public final class MemberFixture {

    private Long id;
    private String nickname = "기본 닉네임";
    private ProfileIcon profileIcon = ProfileIcon.ICON_1;

    private MemberFixture() {
    }

    public static MemberFixture member() {
        return new MemberFixture();
    }

    /** 저장하지 않고 id가 있는 회원이 필요할 때 쓴다. 저장할 회원에는 쓰지 않는다. */
    public MemberFixture id(Long id) {
        this.id = id;
        return this;
    }

    public MemberFixture nickname(String nickname) {
        this.nickname = nickname;
        return this;
    }

    public MemberFixture profileIcon(ProfileIcon profileIcon) {
        this.profileIcon = profileIcon;
        return this;
    }

    public Member create() {
        Member member = Member.signUp(new Nickname(nickname), profileIcon, new SignUpConsent(true, true, true));

        if (id != null) {
            ReflectionTestUtils.setField(member, "id", id);
        }

        return member;
    }

    public static Member saveMember(MemberRepository memberRepository) {
        return memberRepository.saveAndFlush(member().create());
    }

}
