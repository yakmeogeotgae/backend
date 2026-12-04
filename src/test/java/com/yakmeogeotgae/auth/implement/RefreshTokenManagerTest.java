package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class RefreshTokenManagerTest {

    private final RefreshTokenManager refreshTokenManager;
    private final TokenIssuer tokenIssuer;
    private final RefreshTokenRepository refreshTokenRepository;
    private final MemberRepository memberRepository;
    private final JwtProperties jwtProperties;

    @Covers({"15:AC-16", "15:AC-18", "21:AC-8", "38:AC-3"})
    @Test
    void 발급하면_리프레시_토큰의_해시를_저장하고_액세스_토큰은_회원과_그_로그인을_가리킨다() {
        var memberId = saveMember();

        var tokens = refreshTokenManager.issue(memberId);

        var saved = refreshTokenRepository.findAll().getFirst();
        assertThat(saved.getMemberId()).isEqualTo(memberId);
        assertThat(saved.getRefreshTokenHash()).isEqualTo(TokenHasher.hash(tokens.refreshToken()))
            .isNotEqualTo(tokens.refreshToken());
        var access = parse(tokens.accessToken());
        assertThat(access.getSubject()).isEqualTo(memberId.toString());
        assertThat(access.get("rid", String.class)).isEqualTo(saved.getId().toString());
    }

    @Covers({"17:AC-3", "R-AUTH-4"})
    @Test
    void 교체한_앞의_리프레시_토큰으로는_재발급하지_못하고_지금의_토큰으로는_계속_재발급한다() {
        var first = refreshTokenManager.issue(saveMember());
        var second = refreshTokenManager.reissue(first.refreshToken());
        var third = refreshTokenManager.reissue(second.refreshToken());

        assertUnauthenticated(() -> refreshTokenManager.reissue(first.refreshToken()));
        assertUnauthenticated(() -> refreshTokenManager.reissue(second.refreshToken()));
        assertThat(refreshTokenManager.reissue(third.refreshToken()).refreshToken()).isNotBlank();
    }

    @Covers("17:AC-4")
    @Test
    void 저장하지_않은_리프레시_토큰은_거절하고_로그인은_바뀌지_않는다() {
        var memberId = saveMember();
        var login = refreshTokenManager.issue(memberId);

        assertUnauthenticated(() -> refreshTokenManager.reissue(tokenIssuer.issueRefreshToken(memberId)));

        assertThat(refreshTokenRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.getRefreshTokenHash()).isEqualTo(TokenHasher.hash(login.refreshToken()));
            assertThat(saved.getPreviousRefreshTokenHash()).isNull();
        });
    }

    @Covers({"17:AC-7", "R-AUTH-5"})
    @Test
    void 직전의_리프레시_토큰으로_로그아웃해도_로그인이_끝나고_지금의_토큰으로_재발급하지_못한다() {
        var login = refreshTokenManager.issue(saveMember());
        var reissued = refreshTokenManager.reissue(login.refreshToken());

        refreshTokenManager.logout(login.refreshToken());

        assertEnded();
        assertUnauthenticated(() -> refreshTokenManager.reissue(reissued.refreshToken()));
    }

    @Covers("17:AC-11")
    @Test
    void 만료된_리프레시_토큰으로도_로그아웃한다() {
        var memberId = saveMember();
        var fifteenDaysAgo = Clock.fixed(Instant.now().minus(Duration.ofDays(15)), ZoneId.of("Asia/Seoul"));
        var expired = new TokenIssuer(jwtProperties, fifteenDaysAgo).issueRefreshToken(memberId);
        refreshTokenRepository.saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash(expired)));

        refreshTokenManager.logout(expired);

        assertEnded();
    }

    @Covers({"17:AC-6", "17:AC-8", "R-AUTH-2"})
    @Test
    void 한_기기의_재발급과_로그아웃은_다른_기기의_로그인에_영향이_없다() {
        var memberId = saveMember();
        var phone = refreshTokenManager.issue(memberId);
        var tablet = refreshTokenManager.issue(memberId);

        var reissuedPhone = refreshTokenManager.reissue(phone.refreshToken());
        var reissuedTablet = refreshTokenManager.reissue(tablet.refreshToken());
        refreshTokenManager.logout(reissuedTablet.refreshToken());
        var tabletAgain = refreshTokenManager.issue(memberId);

        assertUnauthenticated(() -> refreshTokenManager.reissue(reissuedTablet.refreshToken()));
        assertThat(refreshTokenManager.reissue(reissuedPhone.refreshToken()).refreshToken()).isNotBlank();
        assertThat(refreshTokenManager.reissue(tabletAgain.refreshToken()).refreshToken()).isNotBlank();
    }

    @Covers("20:AC-3")
    @Test
    void 회원의_로그인을_모두_해지해도_먼저_끝난_로그인의_끝난_시각은_바뀌지_않는다() {
        var memberId = saveMember();
        refreshTokenManager.logout(refreshTokenManager.issue(memberId).refreshToken());
        var loggedOut = refreshTokenRepository.findAll().getFirst();
        refreshTokenManager.issue(memberId);

        refreshTokenManager.revokeAll(memberId);

        assertThat(refreshTokenRepository.findAll()).hasSize(2)
            .allMatch(RefreshToken::isDeleted);
        assertThat(refreshTokenRepository.findById(loggedOut.getId()).orElseThrow().getDeletedAt())
            .isEqualTo(loggedOut.getDeletedAt());
    }

    @Covers("96:AC-11")
    @Test
    void 이미_로그아웃한_로그인을_다시_로그아웃해도_끝난_시각은_바뀌지_않는다() {
        var login = RefreshToken.issue(saveMember(), TokenHasher.hash("refresh-token"));
        var loggedOutAt = LocalDateTime.of(2026, 12, 1, 9, 0);
        login.logout(loggedOutAt);
        var loginId = refreshTokenRepository.saveAndFlush(login).getId();

        refreshTokenManager.logout("refresh-token");

        assertThat(refreshTokenRepository.findById(loginId).orElseThrow().getDeletedAt()).isEqualTo(loggedOutAt);
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

    private void assertEnded() {
        assertThat(refreshTokenRepository.findAll()).singleElement()
            .extracting(RefreshToken::isDeleted)
            .isEqualTo(true);
    }

    private void assertUnauthenticated(ThrowingCallable call) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED)
            );
    }

    private Claims parse(String token) {
        return Jwts.parser()
            .verifyWith(jwtProperties.signingKey())
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

}
