package com.yakmeogeotgae.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.application.AuthService;
import com.yakmeogeotgae.auth.application.dto.ReissueRefreshToken;
import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.member.application.dto.ChooseNextLeaders;
import com.yakmeogeotgae.member.application.dto.RevokeAppleToken;
import com.yakmeogeotgae.member.application.dto.UpdateMemberProfile;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.implement.MemberManager;
import com.yakmeogeotgae.member.implement.WithdrawalManager;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

/** 같은 회원의 탈퇴와 다른 요청이 겹치는 경우. */
@IntegrationTest
@RequiredArgsConstructor
class MemberServiceWithdrawalConcurrencyTest {

    private final MemberService memberService;
    private final AuthService authService;
    private final WithdrawalManager withdrawalManager;
    private final MemberManager memberManager;
    private final RefreshTokenManager refreshTokenManager;
    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final TransactionTemplate transactionTemplate;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @AfterEach
    void shutDown() {
        executor.shutdownNow();
    }

    @Covers({"20:AC-8", "R-MEMBER-4", "R-MEMBER-5"})
    @Test
    void 탈퇴가_회원을_읽고_저장하기_전에_온_정보_변경은_거절되고_탈퇴가_남는다() {
        Long memberId = saveMember();

        Future<?> update = sendBeforeCommit(
            () -> withdrawalManager.withdraw(memberId, Map.of()),
            () -> update(memberId)
        );

        assertThatThrownBy(() -> update.get(10, TimeUnit.SECONDS))
            .isInstanceOf(ExecutionException.class)
            .satisfies(e -> assertRejected(e.getCause(), ErrorCode.DEFAULT_NOT_FOUND));
        assertWithdrawn(memberId);
    }

    @Covers({"20:AC-8", "R-MEMBER-4"})
    @Test
    void 정보_변경이_회원을_읽고_저장하기_전에_온_탈퇴는_변경이_끝난_뒤_회원을_탈퇴시킨다() throws Exception {
        Long memberId = saveMember();

        Future<?> withdrawal = sendBeforeCommit(
            () -> memberManager.update(memberId, "누나", ProfileIcon.ICON_3),
            () -> {
                memberService.withdraw(memberId, ChooseNextLeaders.from(Map.of()), RevokeAppleToken.of(null, null));
                return null;
            }
        );

        withdrawal.get(10, TimeUnit.SECONDS);
        assertWithdrawn(memberId);
    }

    @Covers("20:AC-9")
    @Test
    void 탈퇴가_로그인을_읽고_저장하기_전에_온_재발급은_거절된다() {
        Long memberId = saveMember();
        TokenResponse login = refreshTokenManager.issue(memberId);

        Future<?> reissue = sendBeforeCommit(
            () -> withdrawalManager.withdraw(memberId, Map.of()),
            () -> reissue(login.refreshToken())
        );

        assertThatThrownBy(() -> reissue.get(10, TimeUnit.SECONDS))
            .isInstanceOf(ExecutionException.class)
            .satisfies(e -> assertRejected(e.getCause(), ErrorCode.DEFAULT_UNAUTHENTICATED));
        assertLoginsEnded(login.refreshToken());
    }

    @Covers("20:AC-9")
    @Test
    void 재발급이_로그인을_읽고_저장하기_전에_온_탈퇴는_재발급이_끝난_뒤_로그인을_해지한다() throws Exception {
        Long memberId = saveMember();
        TokenResponse login = refreshTokenManager.issue(memberId);
        AtomicReference<TokenResponse> reissued = new AtomicReference<>();

        Future<?> withdrawal = sendBeforeCommit(
            () -> reissued.set(refreshTokenManager.reissue(login.refreshToken())),
            () -> {
                memberService.withdraw(memberId, ChooseNextLeaders.from(Map.of()), RevokeAppleToken.of(null, null));
                return null;
            }
        );

        withdrawal.get(10, TimeUnit.SECONDS);
        assertLoginsEnded(login.refreshToken(), reissued.get().refreshToken());
    }

    /**
     * 앞의 요청이 행을 읽고 저장하기 전에 뒤의 요청을 보낸다. 뒤의 요청은 앞의 저장을 기다려야 해서 대기 시간 안에 끝나지 않는다. 뒤의 요청이 늦게 시작해도 결과는 같다.
     */
    private Future<?> sendBeforeCommit(Runnable first, Callable<?> second) {
        return transactionTemplate.execute(status -> {
            first.run();
            Future<?> later = executor.submit(second);
            assertThatThrownBy(() -> later.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);

            return later;
        });
    }

    /** 가입처럼 회원과 소셜 계정을 함께 저장한다. 탈퇴는 소셜 계정을 지우고 돌려준다. */
    private Long saveMember() {
        Long memberId = memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
        socialAccountRepository.saveAndFlush(SocialAccount.of(memberId, SocialProvider.KAKAO, "1001"));
        return memberId;
    }

    private Member update(Long memberId) {
        return memberService.updateMember(memberId, UpdateMemberProfile.of("누나", ProfileIcon.ICON_3));
    }

    private TokenResponse reissue(String refreshToken) {
        return authService.reissue(ReissueRefreshToken.from(refreshToken));
    }

    private void assertWithdrawn(Long memberId) {
        Member member = memberRepository.findById(memberId).orElseThrow();

        assertThat(member.isDeleted()).isTrue();
        assertThat(member.getNickname()).isNull();
        assertThat(member.getProfileIcon()).isNull();
    }

    private void assertLoginsEnded(String... refreshTokens) {
        assertThat(refreshTokenRepository.findAll()).singleElement()
            .extracting(RefreshToken::isDeleted)
            .isEqualTo(true);
        for (String refreshToken : refreshTokens) {
            assertThatThrownBy(() -> reissue(refreshToken))
                .satisfies(e -> assertRejected(e, ErrorCode.DEFAULT_UNAUTHENTICATED));
        }
    }

    private void assertRejected(Throwable thrown, ErrorCode errorCode) {
        assertThat(thrown).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(errorCode)
        );
    }

}
