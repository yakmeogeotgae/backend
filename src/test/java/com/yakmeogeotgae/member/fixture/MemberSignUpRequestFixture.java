package com.yakmeogeotgae.member.fixture;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.presentation.dto.MemberSignUpRequest;

/** 가입 요청. 동의 세 항목은 모두 동의한 값이다. */
public final class MemberSignUpRequestFixture {

    private SocialProvider provider = SocialProvider.KAKAO;
    private String providerToken = "kakao-token-1";
    private String nickname = "콩이 누나";
    private ProfileIcon profileIcon = ProfileIcon.ICON_1;

    private MemberSignUpRequestFixture() {
    }

    public static MemberSignUpRequestFixture signUpRequest() {
        return new MemberSignUpRequestFixture();
    }

    public MemberSignUpRequestFixture provider(SocialProvider provider) {
        this.provider = provider;
        return this;
    }

    public MemberSignUpRequestFixture providerToken(String providerToken) {
        this.providerToken = providerToken;
        return this;
    }

    public MemberSignUpRequestFixture nickname(String nickname) {
        this.nickname = nickname;
        return this;
    }

    public MemberSignUpRequestFixture profileIcon(ProfileIcon profileIcon) {
        this.profileIcon = profileIcon;
        return this;
    }

    public MemberSignUpRequest create() {
        return new MemberSignUpRequest(provider, providerToken, nickname, profileIcon, true, true, true);
    }

}
