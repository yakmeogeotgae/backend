package com.yakmeogeotgae.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.member.fixture.MemberFixture;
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
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        socialAccountRepository.saveAndFlush(SocialAccount.link(memberId, SocialProvider.KAKAO, "1001"));

        assertThatThrownBy(
            () -> socialAccountRepository.saveAndFlush(SocialAccount.link(memberId, SocialProvider.KAKAO, "1002"))
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Covers({"15:AC-21", "212:AC-6", "R-AUTH-1"})
    @Test
    void 같은_제공자와_소셜_식별자의_소셜_계정을_다른_회원에게_저장하면_거절한다() {
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        Long otherMemberId = MemberFixture.saveMember(memberRepository).getId();
        socialAccountRepository.saveAndFlush(SocialAccount.link(memberId, SocialProvider.KAKAO, "1001"));

        assertThatThrownBy(
            () -> socialAccountRepository.saveAndFlush(SocialAccount.link(otherMemberId, SocialProvider.KAKAO, "1001"))
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

}
