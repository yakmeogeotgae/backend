package com.yakmeogeotgae.member.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.SocialIdentity;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** 탈퇴의 저장이 한 트랜잭션인지 확인한다. 로그인의 해지가 실패하는 경우를 일부러 만든다. */
@IntegrationTest
@RequiredArgsConstructor
class WithdrawalManagerTest {

    private final WithdrawalManager withdrawalManager;
    private final SignUpManager signUpManager;
    private final MemberManager memberManager;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @MockitoSpyBean
    private RefreshTokenManager refreshTokenManager;

    @Covers("68:AC-1")
    @Test
    void 탈퇴하면_지운_소셜_계정을_돌려준다() {
        Member newMember = memberManager.newMember("콩이 누나", ProfileIcon.ICON_1, true, true, true);
        signUpManager.signUp(newMember, new SocialIdentity(SocialProvider.APPLE, "001234.apple-member.0001"));

        SocialIdentity unlinked = withdrawalManager.withdraw(newMember.getId());

        assertThat(unlinked).isEqualTo(new SocialIdentity(SocialProvider.APPLE, "001234.apple-member.0001"));
        assertThat(socialAccountRepository.count()).isZero();
    }

    @Covers("20:AC-1")
    @Test
    void 로그인을_해지하지_못하면_회원은_탈퇴하지_않고_소셜_계정과_로그인이_남는다() {
        Member newMember = memberManager.newMember("콩이 누나", ProfileIcon.ICON_1, true, true, true);
        signUpManager.signUp(newMember, new SocialIdentity(SocialProvider.KAKAO, "1001"));
        doThrow(new IllegalStateException("해지 실패")).when(refreshTokenManager).revokeAll(any());

        assertThatThrownBy(() -> withdrawalManager.withdraw(newMember.getId()))
            .isInstanceOf(IllegalStateException.class);

        Member remaining = memberRepository.findById(newMember.getId()).orElseThrow();
        assertThat(remaining.isActive()).isTrue();
        assertThat(remaining.getNickname().value()).isEqualTo("콩이 누나");
        assertThat(socialAccountRepository.count()).isOne();
        assertThat(refreshTokenRepository.findAll()).hasSize(1)
            .allMatch(RefreshToken::isActive);
    }

}
