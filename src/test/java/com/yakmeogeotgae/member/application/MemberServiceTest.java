package com.yakmeogeotgae.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.dto.command.NewMemberProfile;
import com.yakmeogeotgae.member.dto.command.NewSignUpConsent;
import com.yakmeogeotgae.member.dto.command.NewSocialAccount;
import com.yakmeogeotgae.member.dto.result.SignUpResult;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class MemberServiceTest {

    private static final String APPLE_TOKEN = "apple-id-token-1";
    private static final String APPLE_MEMBER_ID = "001234.apple-member.0001";

    private final MemberService memberService;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final FakeSocialTokenClients providers;

    @BeforeEach
    void confirmTokens() {
        providers.kakao().confirm("kakao-token-1", "1001");
        providers.apple().confirm(APPLE_TOKEN, APPLE_MEMBER_ID);
    }

    @Test
    void 카카오로_가입한_사람이_Apple로_가입하면_새_회원이_생기고_카카오_회원과_소셜_계정은_그대로다() {
        SignUpResult kakao = signUp("kakao-token-1", "콩이 누나", ProfileIcon.ICON_1);

        SignUpResult apple = appleSignUp(APPLE_TOKEN, "nonce-1");

        assertThat(apple.member().getId()).isNotEqualTo(kakao.member().getId());
        assertThat(memberRepository.count()).isEqualTo(2);
        assertThat(saved(kakao.member().getId()).getNickname().value()).isEqualTo("콩이 누나");
        assertThat(socialAccountRepository.findAll())
            .extracting(SocialAccount::getMemberId, SocialAccount::getProvider, SocialAccount::getSocialId)
            .containsExactlyInAnyOrder(
                tuple(kakao.member().getId(), SocialProvider.KAKAO, "1001"),
                tuple(apple.member().getId(), SocialProvider.APPLE, APPLE_MEMBER_ID)
            );
        assertThat(providers.apple().receivedNonces()).containsExactly("nonce-1");
    }

    @Covers({"15:AC-1", "15:AC-2", "R-MEMBER-1"})
    @Test
    void 가입하면_회원과_소셜_계정과_리프레시_토큰이_하나씩_저장되고_토큰과_회원이_돌아온다() {
        providers.kakao().confirm("kakao-token-1", "98765");

        SignUpResult result = signUp("kakao-token-1", "  콩이   누나  ", ProfileIcon.ICON_2);

        Member member = memberRepository.findAll().getFirst();
        assertThat(memberRepository.count()).isEqualTo(1);
        assertThat(member.getNickname().value()).isEqualTo("콩이 누나");
        assertThat(member.getProfileIcon()).isEqualTo(ProfileIcon.ICON_2);
        SocialAccount socialAccount = socialAccountRepository.findAll().getFirst();
        assertThat(socialAccountRepository.count()).isEqualTo(1);
        assertThat(socialAccount.getMemberId()).isEqualTo(member.getId());
        assertThat(socialAccount.getSocialId()).isEqualTo("98765");
        assertThat(refreshTokenRepository.count()).isEqualTo(1);
        assertThat(refreshTokenRepository.findAll().getFirst().getMemberId()).isEqualTo(member.getId());
        assertThat(result.member().getId()).isEqualTo(member.getId());
        assertThat(result.member().getNickname().value()).isEqualTo("콩이 누나");
        assertThat(result.member().getProfileIcon()).isEqualTo(ProfileIcon.ICON_2);
        assertThat(result.tokens().accessToken()).isNotBlank();
        assertThat(result.tokens().refreshToken()).isNotBlank();
        assertThat(providers.kakao().receivedTokens()).containsExactly("kakao-token-1");
    }

    @Covers({"15:AC-10", "R-MEMBER-1"})
    @Test
    void 요청의_값이_규칙에_맞지_않으면_카카오를_부르지_않고_아무것도_저장하지_않는다() {
        assertThatThrownBy(() -> signUp("kakao-token-1", "ㅋㅋ", ProfileIcon.ICON_1)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED)
        );
        assertThat(providers.kakao().receivedTokens()).isEmpty();
        assertNothingSaved();
    }

    @Covers({"15:AC-11", "15:AC-12", "15:AC-13", "R-MEMBER-1"})
    @Test
    void 카카오가_토큰을_확인해_주지_않으면_아무것도_저장하지_않는다() {
        providers.kakao().fail(ErrorCode.DEFAULT_UNAUTHENTICATED);

        assertThatThrownBy(() -> signUp("kakao-token-1", "콩이 누나", ProfileIcon.ICON_1)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED)
        );
        assertNothingSaved();
    }

    @Covers({"15:AC-15", "R-AUTH-1"})
    @Test
    void 같은_카카오_계정의_가입이_동시에_오면_정확히_하나만_성공하고_나머지는_이미_가입했다고_거절한다() throws Exception {
        int requests = 8;
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(requests);
        try {
            List<Future<Object>> futures = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        return signUp("kakao-token-1", "콩이 누나", ProfileIcon.ICON_1);
                    } catch (CustomException e) {
                        return e.getErrorCode();
                    }
                }));
            }
            ready.await(10, TimeUnit.SECONDS);
            start.countDown();

            List<Object> outcomes = new ArrayList<>();
            for (Future<Object> future : futures) {
                outcomes.add(future.get(30, TimeUnit.SECONDS));
            }

            assertThat(outcomes).filteredOn(SignUpResult.class::isInstance).hasSize(1);
            assertThat(outcomes).filteredOn(ErrorCode.class::isInstance)
                .hasSize(requests - 1)
                .containsOnly(ErrorCode.MEMBER_ALREADY_SIGNED_UP);
            assertThat(memberRepository.count()).isEqualTo(1);
            assertThat(socialAccountRepository.count()).isEqualTo(1);
            assertThat(refreshTokenRepository.count()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    private SignUpResult signUp(String providerToken, String nickname, ProfileIcon icon) {
        return memberService.signUp(
            NewSignUpConsent.of(true, true, true),
            NewSocialAccount.of(SocialProvider.KAKAO, providerToken, null),
            NewMemberProfile.of(nickname, icon)
        );
    }

    private SignUpResult appleSignUp(String idToken, String nonce) {
        return memberService.signUp(
            NewSignUpConsent.of(true, true, true),
            NewSocialAccount.of(SocialProvider.APPLE, idToken, nonce),
            NewMemberProfile.of("콩이 누나", ProfileIcon.ICON_1)
        );
    }

    private void assertNothingSaved() {
        assertThat(memberRepository.count()).isZero();
        assertThat(socialAccountRepository.count()).isZero();
        assertThat(refreshTokenRepository.count()).isZero();
    }

    private Member saved(Long memberId) {
        return memberRepository.findById(memberId).orElseThrow();
    }

}
