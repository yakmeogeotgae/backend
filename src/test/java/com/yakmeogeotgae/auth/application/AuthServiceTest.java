package com.yakmeogeotgae.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.auth.application.dto.LoginCredential;
import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.JwtProperties;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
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
class AuthServiceTest {

    private static final String APPLE_TOKEN = "apple-id-token-1";
    private static final String APPLE_MEMBER_ID = "001234.apple-member.0001";
    private static final String KAKAO_MEMBER_ID = "98765";

    private final AuthService authService;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;
    private final FakeSocialTokenClients providers;

    @BeforeEach
    void confirmTokens() {
        providers.kakao().confirm("kakao-token-1", KAKAO_MEMBER_ID);
        providers.apple().confirm(APPLE_TOKEN, APPLE_MEMBER_ID);
    }

    @Covers({"21:AC-1", "21:AC-2", "R-AUTH-2"})
    @Test
    void 가입한_계정으로_다시_로그인하면_앞의_로그인은_그대로이고_하나가_더_생긴다() {
        Long memberId = signedUpMember();
        TokenResponse earlier = login("kakao-token-1");

        TokenResponse tokens = login("kakao-token-1");

        assertThat(tokens.refreshToken()).isNotEqualTo(earlier.refreshToken());
        assertThat(memberRepository.count()).isEqualTo(1);
        assertThat(socialAccountRepository.count()).isEqualTo(1);
        assertThat(refreshTokenRepository.findAll())
            .extracting(RefreshToken::getMemberId, RefreshToken::getRefreshTokenHash)
            .containsExactlyInAnyOrder(
                tuple(memberId, TokenHasher.hash(earlier.refreshToken())),
                tuple(memberId, TokenHasher.hash(tokens.refreshToken()))
            );
        assertThat(providers.kakao().receivedTokens()).containsExactly("kakao-token-1", "kakao-token-1");
    }

    @Covers({"21:AC-9", "R-AUTH-2"})
    @Test
    void 같은_카카오_계정의_로그인이_동시에_오면_모두_성공하고_리프레시_토큰이_요청마다_하나씩_생긴다() throws Exception {
        signedUpMember();
        int requests = 8;
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(requests);
        try {
            List<Future<TokenResponse>> futures = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return login("kakao-token-1");
                }));
            }
            ready.await(10, TimeUnit.SECONDS);
            start.countDown();

            List<String> refreshTokens = new ArrayList<>();
            for (Future<TokenResponse> future : futures) {
                refreshTokens.add(future.get(30, TimeUnit.SECONDS).refreshToken());
            }

            assertThat(refreshTokens).doesNotHaveDuplicates().hasSize(requests);
            assertThat(refreshTokenRepository.count()).isEqualTo(requests);
            assertThat(refreshTokenRepository.findAll())
                .extracting(RefreshToken::getRefreshTokenHash)
                .containsExactlyInAnyOrderElementsOf(refreshTokens.stream().map(TokenHasher::hash).toList());
        } finally {
            executor.shutdownNow();
        }
    }

    @Covers({"19:AC-2", "19:AC-3", "R-AUTH-1"})
    @Test
    void 카카오와_Apple로_각각_가입한_사람은_로그인한_계정의_회원으로_들어간다() {
        Long kakaoMemberId = signedUpMember();
        Long appleMemberId = signedUpMember(SocialProvider.APPLE, APPLE_MEMBER_ID);

        TokenResponse apple = authService.login(appleCredential(APPLE_TOKEN));
        TokenResponse kakao = login("kakao-token-1");

        assertThat(parse(apple.accessToken()).getSubject()).isEqualTo(appleMemberId.toString());
        assertThat(parse(kakao.accessToken()).getSubject()).isEqualTo(kakaoMemberId.toString());
    }

    private Long signedUpMember() {
        return signedUpMember(SocialProvider.KAKAO, KAKAO_MEMBER_ID);
    }

    private Long signedUpMember(SocialProvider provider, String providerMemberId) {
        Long memberId = memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
        socialAccountRepository.saveAndFlush(SocialAccount.of(memberId, provider, providerMemberId));

        return memberId;
    }

    private static LoginCredential appleCredential(String idToken) {
        return LoginCredential.of(SocialProvider.APPLE, idToken);
    }

    private TokenResponse login(String providerToken) {
        return authService.login(LoginCredential.of(SocialProvider.KAKAO, providerToken));
    }

    private Claims parse(String token) {
        return Jwts.parser()
            .verifyWith(Keys.hmacShaKeyFor(jwtProperties.secret().getBytes(StandardCharsets.UTF_8)))
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

}
