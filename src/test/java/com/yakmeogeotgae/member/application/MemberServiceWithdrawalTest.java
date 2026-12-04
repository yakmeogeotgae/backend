package com.yakmeogeotgae.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.FakeAppleAuthorizationClient.Revocation;
import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.auth.application.AuthService;
import com.yakmeogeotgae.auth.application.dto.LoginCredential;
import com.yakmeogeotgae.auth.application.dto.LogoutRefreshToken;
import com.yakmeogeotgae.auth.application.dto.ReissueRefreshToken;
import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.member.application.dto.NewMemberProfile;
import com.yakmeogeotgae.member.application.dto.NewSignUpConsent;
import com.yakmeogeotgae.member.application.dto.NewSocialAccount;
import com.yakmeogeotgae.member.application.dto.RevokeAppleToken;
import com.yakmeogeotgae.member.application.dto.SignUpResult;
import com.yakmeogeotgae.member.application.dto.UpdateMemberProfile;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@IntegrationTest
@RequiredArgsConstructor
class MemberServiceWithdrawalTest {

    private static final String TOKEN = "provider-token-1";
    private static final String OTHER_TOKEN = "provider-token-2";
    private static final String APPLE_MEMBER_ID = "001234.apple-member.0001";
    private static final String CLIENT_ID = "com.yakmeogeotgae.android";
    private static final String CODE = "c1a2b3d4e5f6.0.abcd.authorization-code";
    private static final String ID_TOKEN = "eyJraWQiOiJhcHBsZSJ9.identity-token.signature";
    private static final RevokeAppleToken WITHOUT_APPLE = RevokeAppleToken.of(null, null);
    private static final RevokeAppleToken WITH_APPLE = RevokeAppleToken.of(CODE, ID_TOKEN);

    private final MemberService memberService;
    private final AuthService authService;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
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

        memberService.withdraw(memberId, WITH_APPLE);

        assertThat(memberRepository.findById(memberId).orElseThrow().isDeleted()).isTrue();
        assertThat(socialAccountRepository.findAll()).isEmpty();
        assertThat(providers.appleAuthorization().revocations()).containsExactly(new Revocation(CLIENT_ID, CODE));
    }

    @Covers("68:AC-4")
    @Test
    void Apple_토큰을_해지하지_못해도_탈퇴는_남는다() {
        SignUpResult signUp = signUp(SocialProvider.APPLE, TOKEN);
        providers.appleAuthorization().failRevoke(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);

        memberService.withdraw(signUp.member().getId(), WITH_APPLE);

        assertThat(memberRepository.findById(signUp.member().getId()).orElseThrow().isDeleted()).isTrue();
        assertThat(socialAccountRepository.findAll()).isEmpty();
        assertReissueRejected(signUp.tokens().refreshToken());
    }

    @Covers("68:AC-3")
    @Test
    void Apple_회원이_해지할_값_없이_탈퇴하면_Apple을_부르지_않고_탈퇴한다() {
        Long memberId = signUp(SocialProvider.APPLE, TOKEN).member().getId();

        memberService.withdraw(memberId, WITHOUT_APPLE);

        assertThat(memberRepository.findById(memberId).orElseThrow().isDeleted()).isTrue();
        assertThat(providers.appleAuthorization().identifiedTokens()).isEmpty();
        assertThat(providers.appleAuthorization().revocations()).isEmpty();
    }

    @Covers("68:AC-6")
    @Test
    void 카카오_회원이_인가_코드와_ID_토큰을_보내도_Apple을_부르지_않고_탈퇴한다() {
        Long memberId = signUp(SocialProvider.KAKAO, TOKEN).member().getId();

        memberService.withdraw(memberId, WITH_APPLE);

        assertThat(memberRepository.findById(memberId).orElseThrow().isDeleted()).isTrue();
        assertThat(providers.appleAuthorization().identifiedTokens()).isEmpty();
        assertThat(providers.appleAuthorization().revocations()).isEmpty();
    }

    @Covers("68:AC-7")
    @Test
    void 탈퇴한_Apple_회원이_다시_탈퇴하면_찾을_수_없다고_거절하고_Apple을_부르지_않는다() {
        Long memberId = signUp(SocialProvider.APPLE, TOKEN).member().getId();
        memberService.withdraw(memberId, WITH_APPLE);

        assertThatThrownBy(() -> memberService.withdraw(memberId, WITH_APPLE)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
        );
        assertThat(providers.appleAuthorization().identifiedTokens()).containsExactly(ID_TOKEN);
        assertThat(providers.appleAuthorization().revocations()).hasSize(1);
    }

    @Covers({"20:AC-1", "R-MEMBER-4"})
    @Test
    void 탈퇴하면_회원은_닉네임과_프로필_아이콘_없이_삭제_상태로_남는다() {
        Long memberId = signUp(SocialProvider.KAKAO, TOKEN).member().getId();
        // DB는 시각을 마이크로초까지만 저장한다.
        LocalDateTime before = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);

        memberService.withdraw(memberId, WITHOUT_APPLE);

        Member withdrawn = memberRepository.findById(memberId).orElseThrow();
        assertThat(withdrawn.isDeleted()).isTrue();
        assertThat(withdrawn.getDeletedAt()).isBetween(before, LocalDateTime.now().plusNanos(1_000));
        assertThat(withdrawn.getNickname()).isNull();
        assertThat(withdrawn.getProfileIcon()).isNull();
    }

    @Covers({"20:AC-2", "R-AUTH-3"})
    @ParameterizedTest
    @EnumSource(SocialProvider.class)
    void 탈퇴하면_그_회원의_소셜_계정이_남지_않는다(SocialProvider provider) {
        Long memberId = signUp(provider, TOKEN).member().getId();

        memberService.withdraw(memberId, WITHOUT_APPLE);

        assertThat(socialAccountRepository.findAll()).isEmpty();
    }

    @Covers("20:AC-3")
    @Test
    void 두_기기에_로그인한_회원이_탈퇴하면_어느_기기의_토큰으로도_재발급하지_못한다() {
        SignUpResult signUp = signUp(SocialProvider.KAKAO, TOKEN);
        TokenResponse otherDevice = authService.login(LoginCredential.of(SocialProvider.KAKAO, TOKEN));

        memberService.withdraw(signUp.member().getId(), WITHOUT_APPLE);

        assertThat(refreshTokenRepository.findAll()).hasSize(2)
            .allMatch(RefreshToken::isDeleted);
        assertReissueRejected(signUp.tokens().refreshToken());
        assertReissueRejected(otherDevice.refreshToken());
    }

    @Covers("20:AC-3")
    @Test
    void 먼저_로그아웃한_로그인의_끝난_시각은_탈퇴해도_바뀌지_않는다() {
        SignUpResult signUp = signUp(SocialProvider.KAKAO, TOKEN);
        authService.logout(LogoutRefreshToken.from(signUp.tokens().refreshToken()));
        LocalDateTime loggedOutAt = refreshTokenRepository.findAll().getFirst().getDeletedAt();

        memberService.withdraw(signUp.member().getId(), WITHOUT_APPLE);

        assertThat(refreshTokenRepository.findAll()).extracting(RefreshToken::getDeletedAt)
            .containsExactly(loggedOutAt);
    }

    @Covers("20:AC-4")
    @Test
    void 한_회원이_탈퇴해도_다른_회원의_정보와_로그인은_그대로다() {
        Long memberId = signUp(SocialProvider.KAKAO, TOKEN).member().getId();
        SignUpResult other = signUp(SocialProvider.KAKAO, OTHER_TOKEN);

        memberService.withdraw(memberId, WITHOUT_APPLE);

        Member remaining = memberRepository.findById(other.member().getId()).orElseThrow();
        assertThat(remaining.isActive()).isTrue();
        assertThat(remaining.getNickname().value()).isEqualTo("콩이 누나");
        assertThat(remaining.getProfileIcon()).isEqualTo(ProfileIcon.ICON_2);
        assertThat(socialAccountRepository.findAll()).extracting(SocialAccount::getMemberId)
            .containsExactly(other.member().getId());
        assertThat(authService.reissue(ReissueRefreshToken.from(other.tokens().refreshToken())).refreshToken())
            .isNotBlank();
    }

    @Covers("20:AC-5")
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"내 정보 보기", "내 정보 변경", "탈퇴"})
    void 탈퇴한_회원의_요청은_리소스를_찾을_수_없다고_거절한다(String request) {
        Long memberId = signUp(SocialProvider.KAKAO, TOKEN).member().getId();
        memberService.withdraw(memberId, WITHOUT_APPLE);

        assertThatThrownBy(() -> send(request, memberId)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
        );
    }

    @Covers("20:AC-6")
    @Test
    void 탈퇴한_소셜_계정으로_로그인하면_가입하지_않은_계정이라고_거절한다() {
        memberService.withdraw(signUp(SocialProvider.KAKAO, TOKEN).member().getId(), WITHOUT_APPLE);

        assertThatThrownBy(() -> authService.login(LoginCredential.of(SocialProvider.KAKAO, TOKEN)))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_SIGNED_UP)
            );
    }

    @Covers({"20:AC-7", "R-MEMBER-5"})
    @Test
    void 탈퇴한_소셜_계정으로_다시_가입하면_새_회원이고_앞의_회원과_토큰은_되살아나지_않는다() {
        SignUpResult first = signUp(SocialProvider.KAKAO, TOKEN);
        Long firstId = first.member().getId();
        memberService.withdraw(firstId, WITHOUT_APPLE);

        Long secondId = signUp(SocialProvider.KAKAO, TOKEN).member().getId();

        assertThat(secondId).isNotEqualTo(firstId);
        assertThat(memberRepository.findById(firstId).orElseThrow().isDeleted()).isTrue();
        assertThat(socialAccountRepository.findAll()).extracting(SocialAccount::getMemberId)
            .containsExactly(secondId);
        assertReissueRejected(first.tokens().refreshToken());
    }

    private void send(String request, Long memberId) {
        switch (request) {
            case "내 정보 보기" -> memberService.findMember(memberId);
            case "내 정보 변경" -> memberService.updateMember(memberId, UpdateMemberProfile.of("누나", ProfileIcon.ICON_1));
            case "탈퇴" -> memberService.withdraw(memberId, WITHOUT_APPLE);
            default -> throw new IllegalArgumentException(request);
        }
    }

    private SignUpResult signUp(SocialProvider provider, String providerToken) {
        return memberService.signUp(
            NewSignUpConsent.of(true, true, true),
            NewSocialAccount.of(provider, providerToken),
            NewMemberProfile.of("콩이 누나", ProfileIcon.ICON_2)
        );
    }

    private void assertReissueRejected(String refreshToken) {
        assertThatThrownBy(() -> authService.reissue(ReissueRefreshToken.from(refreshToken)))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED)
            );
    }

}
