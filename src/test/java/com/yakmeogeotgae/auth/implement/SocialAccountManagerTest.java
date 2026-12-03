package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.domain.SignUpConsent;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

/** 소셜 계정으로 회원을 찾는 것과, 사전 확인을 거치지 않고 저장소의 유일 제약이 거절하는 경로(동시 가입에서 진 쪽이 지난다)를 확인한다. */
@IntegrationTest
@RequiredArgsConstructor
class SocialAccountManagerTest {

    private final SocialAccountManager socialAccountManager;
    private final SocialAccountRepository socialAccountRepository;
    private final MemberRepository memberRepository;

    @Covers({"15:AC-14", "15:AC-15", "R-AUTH-1"})
    @Test
    void 이미_저장된_소셜_계정을_다른_회원에게_저장하려_하면_이미_가입한_회원이라고_거절하고_기존_계정은_남는다() {
        Long memberId = saveMember();
        Long otherMemberId = saveMember();
        SocialIdentity identity = new SocialIdentity(SocialProvider.KAKAO, "1001");
        socialAccountManager.append(memberId, identity);

        assertThatThrownBy(() -> socialAccountManager.append(otherMemberId, identity))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEMBER_ALREADY_SIGNED_UP)
            );
        assertThat(socialAccountRepository.count()).isEqualTo(1);
        assertThat(socialAccountRepository.findAll().getFirst().getMemberId()).isEqualTo(memberId);
    }

    @Covers("21:AC-1")
    @Test
    void 가입한_소셜_계정으로_그_회원의_식별자를_찾는다() {
        Long memberId = saveMember();
        saveMember();
        socialAccountManager.append(memberId, new SocialIdentity(SocialProvider.KAKAO, "1001"));

        Long found = socialAccountManager.findMemberId(new SocialIdentity(SocialProvider.KAKAO, "1001"));

        assertThat(found).isEqualTo(memberId);
    }

    @Covers("21:AC-3")
    @Test
    void 가입하지_않은_소셜_계정이면_가입하지_않았다고_거절한다() {
        socialAccountManager.append(saveMember(), new SocialIdentity(SocialProvider.KAKAO, "1001"));

        assertThatThrownBy(() -> socialAccountManager.findMemberId(new SocialIdentity(SocialProvider.KAKAO, "1002")))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_SIGNED_UP)
            );
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            Member.signUp(new Nickname("콩이 누나"), ProfileIcon.ICON_1, new SignUpConsent(true, true, true))
        ).getId();
    }

}
