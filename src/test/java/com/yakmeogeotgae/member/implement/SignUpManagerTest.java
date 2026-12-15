package com.yakmeogeotgae.member.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.dto.command.NewMemberProfile;
import com.yakmeogeotgae.member.dto.command.NewSignUpConsent;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** 저장이 한 트랜잭션인지 보려고 마지막 저장을 일부러 실패시킨다. */
@IntegrationTest
@RequiredArgsConstructor
class SignUpManagerTest {

    private final SignUpManager signUpManager;
    private final MemberManager memberManager;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @MockitoSpyBean
    private RefreshTokenManager refreshTokenManager;

    @Covers("15:AC-1")
    @Test
    void 리프레시_토큰을_저장하지_못하면_회원과_소셜_계정도_남지_않는다() {
        Member newMember = memberManager
            .newMember(NewMemberProfile.of("콩이 누나", ProfileIcon.ICON_1), NewSignUpConsent.of(true, true, true));
        SocialIdentity identity = new SocialIdentity(SocialProvider.KAKAO, "1001");
        doThrow(new IllegalStateException("저장 실패")).when(refreshTokenManager).issue(any());

        assertThatThrownBy(() -> signUpManager.signUp(newMember, identity)).isInstanceOf(IllegalStateException.class);

        assertThat(memberRepository.count()).isZero();
        assertThat(socialAccountRepository.count()).isZero();
        assertThat(refreshTokenRepository.count()).isZero();
    }

}
