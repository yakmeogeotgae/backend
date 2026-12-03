package com.yakmeogeotgae.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.application.dto.LogoutRefreshToken;
import com.yakmeogeotgae.auth.application.dto.ReissueRefreshToken;
import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.JwtProperties;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.auth.implement.TokenResponse;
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
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** 리프레시 토큰의 재발급과 로그아웃. 로그인은 구현 계층으로 바로 만든다. */
@IntegrationTest
@RequiredArgsConstructor
class AuthServiceTokenTest {

    private final AuthService authService;
    private final RefreshTokenManager refreshTokenManager;
    private final TokenIssuer tokenIssuer;
    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;

    @Covers("17:AC-1")
    @Test
    void 지금의_리프레시_토큰으로_재발급하면_같은_로그인의_해시가_새_리프레시_토큰의_것으로_바뀐다() {
        Long memberId = savedMember();
        TokenResponse login = refreshTokenManager.issue(memberId);
        Long loginId = refreshTokenRepository.findAll().getFirst().getId();
        Instant before = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        TokenResponse reissued = reissue(login.refreshToken());

        assertThat(reissued.refreshToken()).isNotEqualTo(login.refreshToken());
        assertThat(refreshTokenRepository.findAll()).singleElement().satisfies(refreshToken -> {
            assertThat(refreshToken.getId()).isEqualTo(loginId);
            assertThat(refreshToken.getRefreshTokenHash()).isEqualTo(TokenHasher.hash(reissued.refreshToken()));
            assertThat(refreshToken.getPreviousRefreshTokenHash()).isEqualTo(TokenHasher.hash(login.refreshToken()));
        });
        Claims access = parse(reissued.accessToken());
        assertThat(access.getSubject()).isEqualTo(memberId.toString());
        assertThat(access.get("rid", String.class)).isEqualTo(loginId.toString());
        Claims refresh = parse(reissued.refreshToken());
        assertThat(refresh.getIssuedAt().toInstant()).isBetween(before, Instant.now());
        assertThat(refresh.getExpiration().toInstant())
            .isEqualTo(refresh.getIssuedAt().toInstant().plus(Duration.ofDays(14)));
    }

    @Covers("17:AC-1")
    @Test
    void 재발급으로_받은_리프레시_토큰으로_다시_재발급한다() {
        TokenResponse login = refreshTokenManager.issue(savedMember());

        TokenResponse second = reissue(reissue(login.refreshToken()).refreshToken());

        assertThat(refreshTokenRepository.findAll()).singleElement()
            .extracting(RefreshToken::getRefreshTokenHash)
            .isEqualTo(TokenHasher.hash(second.refreshToken()));
    }

    @Covers({"17:AC-3", "R-AUTH-4"})
    @Test
    void 교체한_앞의_리프레시_토큰으로는_재발급하지_못하고_지금의_토큰으로는_계속_재발급한다() {
        TokenResponse login = refreshTokenManager.issue(savedMember());
        TokenResponse second = reissue(login.refreshToken());
        TokenResponse third = reissue(second.refreshToken());

        assertUnauthenticated(() -> reissue(login.refreshToken()));
        assertUnauthenticated(() -> reissue(second.refreshToken()));
        assertThat(reissue(third.refreshToken()).refreshToken()).isNotBlank();
    }

    @Covers("17:AC-4")
    @Test
    void 이_서버가_서명했어도_저장하지_않은_리프레시_토큰은_거절하고_로그인은_바뀌지_않는다() {
        Long memberId = savedMember();
        TokenResponse login = refreshTokenManager.issue(memberId);

        assertUnauthenticated(() -> reissue(tokenIssuer.issueRefreshToken(memberId)));

        assertUnchanged(login);
    }

    @Covers("17:AC-4")
    @Test
    void 액세스_토큰으로는_재발급하지_못하고_로그인은_바뀌지_않는다() {
        TokenResponse login = refreshTokenManager.issue(savedMember());

        assertUnauthenticated(() -> reissue(login.accessToken()));

        assertUnchanged(login);
    }

    @Covers("17:AC-5")
    @Test
    void 만료된_지금의_리프레시_토큰으로는_재발급하지_못하고_로그인은_바뀌지_않는다() {
        String expired = savedExpiredLogin();

        assertUnauthenticated(() -> reissue(expired));

        assertThat(refreshTokenRepository.findAll()).singleElement()
            .extracting(RefreshToken::getRefreshTokenHash)
            .isEqualTo(TokenHasher.hash(expired));
    }

    @Covers("R-AUTH-2")
    @Test
    void 한_기기가_재발급해도_다른_기기의_로그인은_바뀌지_않는다() {
        Long memberId = savedMember();
        TokenResponse phone = refreshTokenManager.issue(memberId);
        TokenResponse tablet = refreshTokenManager.issue(memberId);

        reissue(phone.refreshToken());

        assertThat(storedHashes()).contains(TokenHasher.hash(tablet.refreshToken()));
        assertThat(reissue(tablet.refreshToken()).refreshToken()).isNotBlank();
    }

    @Covers({"17:AC-6", "R-AUTH-5"})
    @Test
    void 지금의_리프레시_토큰으로_로그아웃하면_로그인이_끝나고_그_토큰으로_재발급하지_못한다() {
        TokenResponse login = refreshTokenManager.issue(savedMember());

        logout(login.refreshToken());

        assertThat(refreshTokenRepository.findAll()).singleElement()
            .extracting(RefreshToken::isDeleted)
            .isEqualTo(true);
        assertUnauthenticated(() -> reissue(login.refreshToken()));
    }

    @Covers({"17:AC-7", "R-AUTH-5"})
    @Test
    void 직전의_리프레시_토큰으로_로그아웃해도_로그인이_끝나고_지금의_토큰으로_재발급하지_못한다() {
        TokenResponse login = refreshTokenManager.issue(savedMember());
        TokenResponse reissued = reissue(login.refreshToken());

        logout(login.refreshToken());

        assertThat(refreshTokenRepository.findAll()).singleElement()
            .extracting(RefreshToken::isDeleted)
            .isEqualTo(true);
        assertUnauthenticated(() -> reissue(reissued.refreshToken()));
    }

    @Covers({"17:AC-8", "R-AUTH-2"})
    @Test
    void 한_기기에서_로그아웃해도_다른_기기는_재발급하고_로그아웃한_기기는_다시_로그인한다() {
        Long memberId = savedMember();
        TokenResponse phone = refreshTokenManager.issue(memberId);
        TokenResponse tablet = refreshTokenManager.issue(memberId);

        logout(tablet.refreshToken());
        TokenResponse tabletAgain = refreshTokenManager.issue(memberId);

        assertThat(reissue(phone.refreshToken()).refreshToken()).isNotBlank();
        assertThat(reissue(tabletAgain.refreshToken()).refreshToken()).isNotBlank();
        assertUnauthenticated(() -> reissue(tablet.refreshToken()));
    }

    @Covers("17:AC-11")
    @Test
    void 만료된_지금의_리프레시_토큰으로도_로그아웃한다() {
        String expired = savedExpiredLogin();

        logout(expired);

        assertThat(refreshTokenRepository.findAll()).singleElement()
            .extracting(RefreshToken::isDeleted)
            .isEqualTo(true);
    }

    /** 15일 전에 발급해 이미 만료된 리프레시 토큰의 로그인을 저장하고 그 토큰을 돌려준다. */
    private String savedExpiredLogin() {
        Long memberId = savedMember();
        Clock fifteenDaysAgo = Clock.fixed(Instant.now().minus(Duration.ofDays(15)), ZoneId.of("Asia/Seoul"));
        String expired = new TokenIssuer(jwtProperties, fifteenDaysAgo).issueRefreshToken(memberId);
        refreshTokenRepository.saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash(expired)));

        return expired;
    }

    private void logout(String refreshToken) {
        authService.logout(LogoutRefreshToken.from(refreshToken));
    }

    private TokenResponse reissue(String refreshToken) {
        return authService.reissue(ReissueRefreshToken.from(refreshToken));
    }

    private Long savedMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

    private List<String> storedHashes() {
        return refreshTokenRepository.findAll().stream().map(RefreshToken::getRefreshTokenHash).toList();
    }

    private void assertUnchanged(TokenResponse login) {
        assertThat(refreshTokenRepository.findAll()).singleElement().satisfies(refreshToken -> {
            assertThat(refreshToken.getRefreshTokenHash()).isEqualTo(TokenHasher.hash(login.refreshToken()));
            assertThat(refreshToken.getPreviousRefreshTokenHash()).isNull();
        });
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
