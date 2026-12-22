package com.yakmeogeotgae.member.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.implement.TokenManager;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import com.yakmeogeotgae.family.implement.InviteCodeManager;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.dto.command.NewMemberProfile;
import com.yakmeogeotgae.member.dto.command.NewSignUpConsent;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** 저장이 한 트랜잭션인지 보려고 로그인의 해지를 일부러 실패시킨다. */
@IntegrationTest
@RequiredArgsConstructor
class WithdrawalManagerTest {

    private final WithdrawalManager withdrawalManager;
    private final SignUpManager signUpManager;
    private final MemberManager memberManager;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final InviteCodeManager inviteCodeManager;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final InviteCodeRepository inviteCodeRepository;
    private final PetRepository petRepository;

    @MockitoSpyBean
    private TokenManager tokenManager;

    @Covers("20:AC-1")
    @Test
    void 로그인을_해지하지_못하면_회원은_탈퇴하지_않고_소셜_계정과_로그인이_남는다() {
        Member newMember = memberManager
            .newMember(NewMemberProfile.of("콩이 누나", ProfileIcon.ICON_1), NewSignUpConsent.of(true, true, true));
        signUpManager.signUp(newMember, new SocialIdentity(SocialProvider.KAKAO, "1001"));
        doThrow(new IllegalStateException("해지 실패")).when(tokenManager).revokeAll(any());

        assertThatThrownBy(() -> withdrawalManager.withdraw(newMember.getId(), Map.of()))
            .isInstanceOf(IllegalStateException.class);

        Member remaining = memberRepository.findById(newMember.getId()).orElseThrow();
        assertThat(remaining.isActive()).isTrue();
        assertThat(remaining.getNickname().value()).isEqualTo("콩이 누나");
        assertThat(socialAccountRepository.count()).isOne();
        assertThat(refreshTokenRepository.findAll()).hasSize(1)
            .allMatch(RefreshToken::isActive);
    }

    @Test
    void 혼자인_가족_여럿의_가족장이_탈퇴하면_가족과_그_가족의_초대_코드와_반려동물이_남지_않는다() {
        var memberId = signUp();
        var invitedFamilyId = familyManager.create(memberId, "우리 가족").getId();
        inviteCodeManager.issue(invitedFamilyId, memberId);
        PetFixture.savePet(petRepository, invitedFamilyId);
        familyManager.create(memberId, "본가");

        withdrawalManager.withdraw(memberId, Map.of());

        assertThat(familyRepository.count()).isZero();
        assertThat(familyMemberRepository.count()).isZero();
        assertThat(inviteCodeRepository.count()).isZero();
        assertThat(petRepository.count()).isZero();
        assertThat(memberRepository.findById(memberId).orElseThrow().isDeleted()).isTrue();
    }

    @Test
    void 삭제한_가족의_마지막_안내를_확인하지_않은_회원이_탈퇴하면_가족과_구성원의_행이_남지_않는다() {
        var memberId = signUp();
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = familyManager.create(leaderId, "우리 가족").getId();
        familyMemberManager.join(familyId, memberId);
        familyMemberManager.remove(familyId, leaderId, memberId);
        familyManager.delete(familyId, leaderId);

        withdrawalManager.withdraw(memberId, Map.of());

        assertThat(familyRepository.count()).isZero();
        assertThat(familyMemberRepository.count()).isZero();
    }

    @Covers("65:AC-5")
    @Test
    void 다음_가족장을_고르지_않은_가족이_있으면_탈퇴를_거절하고_아무것도_바뀌지_않는다() {
        var memberId = signUp();
        var aloneId = familyManager.create(memberId, "본가").getId();
        inviteCodeManager.issue(aloneId, memberId);
        var ledId = familyManager.create(memberId, "우리 가족").getId();
        familyMemberManager.join(ledId, MemberFixture.saveMember(memberRepository).getId());

        assertThatThrownBy(() -> withdrawalManager.withdraw(memberId, Map.of())).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FAMILY_NEXT_LEADER_REQUIRED)
        );

        assertThat(memberRepository.findById(memberId).orElseThrow().isActive()).isTrue();
        assertThat(socialAccountRepository.count()).isOne();
        assertThat(refreshTokenRepository.findAll()).hasSize(1)
            .allMatch(RefreshToken::isActive);
        assertThat(familyRepository.findAll()).hasSize(2)
            .allMatch(Family::isActive);
        assertThat(familyMemberRepository.findAll()).hasSize(3)
            .allMatch(FamilyMember::isActive);
        assertThat(inviteCodeRepository.count()).isOne();
    }

    private Long signUp() {
        Member newMember = memberManager
            .newMember(NewMemberProfile.of("콩이 누나", ProfileIcon.ICON_1), NewSignUpConsent.of(true, true, true));
        signUpManager.signUp(newMember, new SocialIdentity(SocialProvider.KAKAO, "1001"));

        return newMember.getId();
    }

}
