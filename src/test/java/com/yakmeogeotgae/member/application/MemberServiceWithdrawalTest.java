package com.yakmeogeotgae.member.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.FakeAppleAuthorizationClient.Revocation;
import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.auth.application.AuthService;
import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.command.LoginCredential;
import com.yakmeogeotgae.auth.dto.command.ReissueRefreshToken;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.dto.command.ChooseNextLeaders;
import com.yakmeogeotgae.member.dto.command.NewMemberProfile;
import com.yakmeogeotgae.member.dto.command.NewSignUpConsent;
import com.yakmeogeotgae.member.dto.command.NewSocialAccount;
import com.yakmeogeotgae.member.dto.command.RevokeAppleToken;
import com.yakmeogeotgae.member.dto.result.SignUpResult;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class MemberServiceWithdrawalTest {

    private static final String TOKEN = "provider-token-1";
    private static final String OTHER_TOKEN = "provider-token-2";
    private static final String APPLE_MEMBER_ID = "001234.apple-member.0001";
    private static final String CLIENT_ID = "com.yakmeogeotgae.android";
    private static final String CODE = "c1a2b3d4e5f6.0.abcd.authorization-code";
    private static final String ID_TOKEN = "eyJraWQiOiJhcHBsZSJ9.identity-token.signature";
    private static final ChooseNextLeaders NO_NEXT_LEADERS = ChooseNextLeaders.from(Map.of());
    private static final RevokeAppleToken WITHOUT_APPLE = RevokeAppleToken.of(null, null);
    private static final RevokeAppleToken WITH_APPLE = RevokeAppleToken.of(CODE, ID_TOKEN);

    private final MemberService memberService;
    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final AuthService authService;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final FakeSocialTokenClients providers;

    @BeforeEach
    void confirmTokens() {
        providers.kakao().confirm(TOKEN, "1001");
        providers.kakao().confirm(OTHER_TOKEN, "1002");
        providers.apple().confirm(TOKEN, APPLE_MEMBER_ID);
        providers.appleAuthorization().confirm(ID_TOKEN, APPLE_MEMBER_ID, CLIENT_ID);
    }

    @Covers("68:AC-1")
    @Test
    void Apple_회원이_인가_코드와_ID_토큰으로_탈퇴하면_탈퇴하고_Apple_토큰을_해지한다() {
        Long memberId = signUp(SocialProvider.APPLE, TOKEN).member().getId();

        memberService.withdraw(memberId, NO_NEXT_LEADERS, WITH_APPLE);

        assertThat(memberRepository.findById(memberId).orElseThrow().isDeleted()).isTrue();
        assertThat(socialAccountRepository.findAll()).isEmpty();
        assertThat(providers.appleAuthorization().revocations()).containsExactly(new Revocation(CLIENT_ID, CODE));
    }

    @Covers("68:AC-4")
    @Test
    void Apple_토큰을_해지하지_못해도_탈퇴는_남는다() {
        SignUpResult signUp = signUp(SocialProvider.APPLE, TOKEN);
        providers.appleAuthorization().failRevoke(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);

        memberService.withdraw(signUp.member().getId(), NO_NEXT_LEADERS, WITH_APPLE);

        assertThat(memberRepository.findById(signUp.member().getId()).orElseThrow().isDeleted()).isTrue();
        assertThat(socialAccountRepository.findAll()).isEmpty();
        assertReissueRejected(signUp.tokens().refreshToken());
    }

    @Covers({"20:AC-5", "68:AC-7"})
    @Test
    void 탈퇴한_Apple_회원이_다시_탈퇴하면_찾을_수_없다고_거절하고_Apple을_부르지_않는다() {
        Long memberId = signUp(SocialProvider.APPLE, TOKEN).member().getId();
        memberService.withdraw(memberId, NO_NEXT_LEADERS, WITH_APPLE);

        assertThatThrownBy(() -> memberService.withdraw(memberId, NO_NEXT_LEADERS, WITH_APPLE)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
        );
        assertThat(providers.appleAuthorization().identifiedTokens()).containsExactly(ID_TOKEN);
        assertThat(providers.appleAuthorization().revocations()).hasSize(1);
    }

    @Covers("65:AC-5")
    @Test
    void 다음_가족장을_고르지_않아_거절된_Apple_회원의_탈퇴는_Apple을_부르지_않는다() {
        Long memberId = signUp(SocialProvider.APPLE, TOKEN).member().getId();
        Long familyId = familyManager.create(memberId, "우리 가족").getId();
        familyMemberManager.join(familyId, signUp(SocialProvider.KAKAO, OTHER_TOKEN).member().getId());

        assertThatThrownBy(() -> memberService.withdraw(memberId, NO_NEXT_LEADERS, WITH_APPLE)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FAMILY_NEXT_LEADER_REQUIRED)
        );
        assertThat(providers.appleAuthorization().identifiedTokens()).isEmpty();
        assertThat(providers.appleAuthorization().revocations()).isEmpty();
    }

    @Test
    void 카카오_회원이_탈퇴하면_탈퇴하고_그_회원의_카카오_연결을_해제한다() {
        Long memberId = signUp(SocialProvider.KAKAO, TOKEN).member().getId();

        memberService.withdraw(memberId, NO_NEXT_LEADERS, WITHOUT_APPLE);

        assertThat(memberRepository.findById(memberId).orElseThrow().isDeleted()).isTrue();
        assertThat(providers.kakaoConnection().disconnections()).containsExactly("1001");
    }

    @Test
    void 카카오_연결을_해제하지_못해도_탈퇴는_남는다() {
        SignUpResult signUp = signUp(SocialProvider.KAKAO, TOKEN);
        providers.kakaoConnection().fail(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);

        memberService.withdraw(signUp.member().getId(), NO_NEXT_LEADERS, WITHOUT_APPLE);

        assertThat(providers.kakaoConnection().disconnections()).hasSize(1);
        assertThat(memberRepository.findById(signUp.member().getId()).orElseThrow().isDeleted()).isTrue();
        assertThat(socialAccountRepository.findAll()).isEmpty();
        assertReissueRejected(signUp.tokens().refreshToken());
    }

    @Test
    void 다음_가족장을_고르지_않아_거절된_카카오_회원의_탈퇴는_카카오_연결을_해제하지_않는다() {
        Long memberId = signUp(SocialProvider.KAKAO, TOKEN).member().getId();
        Long familyId = familyManager.create(memberId, "우리 가족").getId();
        familyMemberManager.join(familyId, signUp(SocialProvider.KAKAO, OTHER_TOKEN).member().getId());

        assertRejected(
            () -> memberService.withdraw(memberId, NO_NEXT_LEADERS, WITHOUT_APPLE),
            ErrorCode.FAMILY_NEXT_LEADER_REQUIRED
        );
        assertThat(providers.kakaoConnection().disconnections()).isEmpty();
    }

    @Test
    void 탈퇴하면_그_회원의_정보와_모든_기기의_로그인이_사라지고_다른_회원은_그대로다() {
        SignUpResult signUp = signUp(SocialProvider.KAKAO, TOKEN);
        TokenResponse otherDevice = authService.login(LoginCredential.of(SocialProvider.KAKAO, TOKEN, null));
        SignUpResult other = signUp(SocialProvider.KAKAO, OTHER_TOKEN);
        // DB는 시각을 마이크로초까지만 저장한다.
        LocalDateTime before = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);

        memberService.withdraw(signUp.member().getId(), NO_NEXT_LEADERS, WITHOUT_APPLE);

        Member withdrawn = memberRepository.findById(signUp.member().getId()).orElseThrow();
        assertThat(withdrawn.isDeleted()).isTrue();
        assertThat(withdrawn.getDeletedAt()).isBetween(before, LocalDateTime.now().plusNanos(1_000));
        assertThat(withdrawn.getNickname()).isNull();
        assertThat(withdrawn.getProfileIcon()).isNull();
        assertReissueRejected(signUp.tokens().refreshToken());
        assertReissueRejected(otherDevice.refreshToken());
        Member remaining = memberRepository.findById(other.member().getId()).orElseThrow();
        assertThat(remaining.isActive()).isTrue();
        assertThat(remaining.getNickname().value()).isEqualTo("콩이 누나");
        assertThat(remaining.getProfileIcon()).isEqualTo(ProfileIcon.ICON_2);
        assertThat(socialAccountRepository.findAll()).extracting(SocialAccount::getMemberId)
            .containsExactly(other.member().getId());
        assertThat(authService.reissue(ReissueRefreshToken.from(other.tokens().refreshToken())).refreshToken())
            .isNotBlank();
    }

    private SignUpResult signUp(SocialProvider provider, String providerToken) {
        return memberService.signUp(
            NewSignUpConsent.of(true, true, true),
            NewSocialAccount.of(provider, providerToken, null),
            NewMemberProfile.of("콩이 누나", ProfileIcon.ICON_2)
        );
    }

    private void assertReissueRejected(String refreshToken) {
        assertRejected(
            () -> authService.reissue(ReissueRefreshToken.from(refreshToken)),
            ErrorCode.DEFAULT_UNAUTHENTICATED
        );
    }

}
