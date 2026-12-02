package com.yakmeogeotgae.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.domain.SignUpConsent;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

@IntegrationTest
@RequiredArgsConstructor
class SocialAccountRepositoryTest {

    private final SocialAccountRepository socialAccountRepository;
    private final MemberRepository memberRepository;

    @Covers({"15:AC-21", "R-AUTH-1"})
    @Test
    void 같은_회원에게_소셜_계정을_둘_저장하면_거절한다() {
        Long memberId = saveMember();
        socialAccountRepository.saveAndFlush(SocialAccount.of(memberId, SocialProvider.KAKAO, "1001"));

        assertThatThrownBy(
            () -> socialAccountRepository.saveAndFlush(SocialAccount.of(memberId, SocialProvider.KAKAO, "1002"))
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Covers({"15:AC-21", "R-AUTH-1"})
    @Test
    void 같은_제공자_회원_ID의_소셜_계정을_다른_회원에게_저장하면_거절한다() {
        Long memberId = saveMember();
        Long otherMemberId = saveMember();
        socialAccountRepository.saveAndFlush(SocialAccount.of(memberId, SocialProvider.KAKAO, "1001"));

        assertThatThrownBy(
            () -> socialAccountRepository.saveAndFlush(SocialAccount.of(otherMemberId, SocialProvider.KAKAO, "1001"))
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Covers({"15:AC-21", "R-AUTH-1"})
    @Test
    void 다른_회원의_다른_제공자_회원_ID의_소셜_계정은_함께_저장된다() {
        socialAccountRepository.saveAndFlush(SocialAccount.of(saveMember(), SocialProvider.KAKAO, "1001"));
        socialAccountRepository.saveAndFlush(SocialAccount.of(saveMember(), SocialProvider.KAKAO, "1002"));

        assertThat(socialAccountRepository.count()).isEqualTo(2);
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            Member.signUp(new Nickname("콩이 누나"), ProfileIcon.ICON_1, new SignUpConsent(true, true, true))
        ).getId();
    }

}
