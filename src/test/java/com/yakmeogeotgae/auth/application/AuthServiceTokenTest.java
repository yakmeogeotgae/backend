package com.yakmeogeotgae.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** 리프레시 토큰의 재발급. 로그인은 구현 계층으로 바로 만든다. */
@IntegrationTest
@RequiredArgsConstructor
class AuthServiceTokenTest {

    private final AuthService authService;
    private final RefreshTokenManager refreshTokenManager;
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

    @Covers("17:AC-5")
    @Test
    void 만료된_지금의_리프레시_토큰으로는_재발급하지_못하고_로그인은_바뀌지_않는다() {
        String expired = savedExpiredLogin();

        assertUnauthenticated(() -> reissue(expired));

        assertThat(refreshTokenRepository.findAll()).singleElement()
            .extracting(RefreshToken::getRefreshTokenHash)
            .isEqualTo(TokenHasher.hash(expired));
    }

    /** 15일 전에 발급해 이미 만료된 리프레시 토큰의 로그인을 저장하고 그 토큰을 돌려준다. */
    private String savedExpiredLogin() {
        Long memberId = savedMember();
        Clock fifteenDaysAgo = Clock.fixed(Instant.now().minus(Duration.ofDays(15)), ZoneId.of("Asia/Seoul"));
        String expired = new TokenIssuer(jwtProperties, fifteenDaysAgo).issueRefreshToken(memberId);
        refreshTokenRepository.saveAndFlush(RefreshToken.issue(memberId, TokenHasher.hash(expired)));

        return expired;
    }

    private TokenResponse reissue(String refreshToken) {
        return authService.reissue(ReissueRefreshToken.from(refreshToken));
    }

    private Long savedMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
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
