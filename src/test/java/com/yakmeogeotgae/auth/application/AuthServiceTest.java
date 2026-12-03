package com.yakmeogeotgae.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.FakeAppleServer;
import com.yakmeogeotgae.auth.FakeKakaoServer;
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
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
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
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@IntegrationTest
@RequiredArgsConstructor
class AuthServiceTest {

    private static final FakeKakaoServer KAKAO = new FakeKakaoServer();
    private static final FakeAppleServer APPLE = new FakeAppleServer();
    private static final String APPLE_MEMBER_ID = "001234.apple-member.0001";
    private static final String KAKAO_MEMBER_ID = "98765";

    private final AuthService authService;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;

    @DynamicPropertySource
    static void kakaoProperties(DynamicPropertyRegistry registry) {
        registry.add("kakao.api-base-url", KAKAO::baseUrl);
        registry.add("apple.api-base-url", APPLE::baseUrl);
    }

    @AfterAll
    static void stopKakao() {
        KAKAO.close();
        APPLE.close();
    }

    @BeforeEach
    void resetKakao() {
        KAKAO.reset();
        APPLE.reset();
        KAKAO.respond(200, FakeKakaoServer.tokenInfo(Long.parseLong(KAKAO_MEMBER_ID), 12345L));
    }

    @Covers("21:AC-1")
    @Test
    void 가입한_카카오_계정으로_로그인하면_리프레시_토큰이_하나_생기고_회원과_소셜_계정은_늘지_않는다() {
        Long memberId = signedUpMember();

        TokenResponse tokens = login("kakao-token-1");

        assertThat(tokens.accessToken()).isNotBlank();
        assertThat(tokens.refreshToken()).isNotBlank();
        assertThat(memberRepository.count()).isEqualTo(1);
        assertThat(socialAccountRepository.count()).isEqualTo(1);
        assertThat(refreshTokenRepository.count()).isEqualTo(1);
        assertThat(refreshTokenRepository.findAll().getFirst().getMemberId()).isEqualTo(memberId);
        assertThat(KAKAO.receivedAuthorizations()).containsExactly("Bearer kakao-token-1");
    }

    @Covers({"21:AC-2", "R-AUTH-2"})
    @Test
    void 이미_리프레시_토큰이_있는_회원이_다시_로그인하면_앞의_리프레시_토큰은_그대로이고_하나가_더_생긴다() {
        Long memberId = signedUpMember();
        RefreshToken earlier = refreshTokenRepository.save(RefreshToken.issue(memberId, "e".repeat(64)));

        TokenResponse tokens = login("kakao-token-1");

        assertThat(refreshTokenRepository.count()).isEqualTo(2);
        RefreshToken kept = refreshTokenRepository.findById(earlier.getId()).orElseThrow();
        assertThat(kept.getRefreshTokenHash()).isEqualTo("e".repeat(64));
        assertThat(refreshTokenRepository.findAll())
            .extracting(RefreshToken::getRefreshTokenHash)
            .contains(TokenHasher.hash(tokens.refreshToken()));
    }

    @Covers({"21:AC-2", "R-AUTH-2"})
    @Test
    void 같은_회원이_두_번_로그인하면_리프레시_토큰이_서로_다르다() {
        signedUpMember();

        TokenResponse first = login("kakao-token-1");
        TokenResponse second = login("kakao-token-1");

        assertThat(first.refreshToken()).isNotEqualTo(second.refreshToken());
        assertThat(refreshTokenRepository.count()).isEqualTo(2);
    }

    @Covers("21:AC-3")
    @Test
    void 가입하지_않은_카카오_계정으로_로그인하면_거절하고_아무것도_생기지_않는다() {
        signedUpMember();
        KAKAO.respond(200, FakeKakaoServer.tokenInfo(11111L, 12345L));

        assertThatThrownBy(() -> login("kakao-token-2"))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_SIGNED_UP)
            );
        assertThat(memberRepository.count()).isEqualTo(1);
        assertThat(socialAccountRepository.count()).isEqualTo(1);
        assertThat(refreshTokenRepository.count()).isZero();
    }

    @Covers("21:AC-7")
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "401|{}|DEFAULT_UNAUTHENTICATED",
        "200|{\"id\":98765,\"app_id\":99999}|DEFAULT_UNAUTHENTICATED",
        "500|{}|AUTH_PROVIDER_UNAVAILABLE"
    })
    void 카카오가_토큰을_확인해_주지_않으면_거절하고_리프레시_토큰이_생기지_않는다(int status, String body, ErrorCode expected) {
        signedUpMember();
        KAKAO.respond(status, body);

        assertThatThrownBy(() -> login("kakao-token-1"))
            .isInstanceOfSatisfying(CustomException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
        assertThat(refreshTokenRepository.count()).isZero();
    }

    @Covers({"21:AC-8", "38:AC-3"})
    @Test
    void 액세스_토큰은_로그인한_회원과_이번에_생긴_리프레시_토큰을_가리킨다() {
        Long memberId = signedUpMember();
        refreshTokenRepository.save(RefreshToken.issue(memberId, "e".repeat(64)));

        TokenResponse tokens = login("kakao-token-1");

        RefreshToken created = refreshTokenRepository.findAll()
            .stream()
            .filter(refreshToken -> !refreshToken.getRefreshTokenHash().equals("e".repeat(64)))
            .findFirst()
            .orElseThrow();
        Claims claims = parse(tokens.accessToken());
        assertThat(claims.getSubject()).isEqualTo(memberId.toString());
        assertThat(claims.get("rid", String.class)).isEqualTo(created.getId().toString());
    }

    @Covers({"21:AC-8", "15:AC-18"})
    @Test
    void 리프레시_토큰은_원문이_아닌_해시만_저장한다() {
        signedUpMember();

        TokenResponse tokens = login("kakao-token-1");

        String stored = refreshTokenRepository.findAll().getFirst().getRefreshTokenHash();
        assertThat(stored).isEqualTo(TokenHasher.hash(tokens.refreshToken()));
        assertThat(stored).isNotEqualTo(tokens.refreshToken());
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

    @Covers("19:AC-2")
    @Test
    void 가입한_Apple_계정으로_로그인하면_그_회원의_리프레시_토큰이_하나_생긴다() {
        Long memberId = signedUpMember(SocialProvider.APPLE, APPLE_MEMBER_ID);

        TokenResponse tokens = authService.login(appleCredential(APPLE.idToken(APPLE_MEMBER_ID)));

        assertThat(memberRepository.count()).isEqualTo(1);
        assertThat(socialAccountRepository.count()).isEqualTo(1);
        assertThat(refreshTokenRepository.findAll()).singleElement().satisfies(refreshToken -> {
            assertThat(refreshToken.getMemberId()).isEqualTo(memberId);
            assertThat(refreshToken.getRefreshTokenHash()).isEqualTo(TokenHasher.hash(tokens.refreshToken()));
        });
    }

    @Covers({"19:AC-3", "R-AUTH-1"})
    @Test
    void 카카오와_Apple로_각각_가입한_사람은_로그인한_계정의_회원으로_들어간다() {
        Long kakaoMemberId = signedUpMember();
        Long appleMemberId = signedUpMember(SocialProvider.APPLE, APPLE_MEMBER_ID);

        TokenResponse apple = authService.login(appleCredential(APPLE.idToken(APPLE_MEMBER_ID)));
        TokenResponse kakao = login("kakao-token-1");

        assertThat(parse(apple.accessToken()).getSubject()).isEqualTo(appleMemberId.toString());
        assertThat(parse(kakao.accessToken()).getSubject()).isEqualTo(kakaoMemberId.toString());
    }

    @Covers({"19:AC-4", "19:AC-6"})
    @ParameterizedTest
    @CsvSource({"https://evil.example.com, 200, DEFAULT_UNAUTHENTICATED",
        "https://appleid.apple.com, 500, AUTH_PROVIDER_UNAVAILABLE"})
    void Apple_ID_토큰의_확인이_실패하면_리프레시_토큰이_생기지_않는다(String issuer, int keysStatus, ErrorCode expected) {
        signedUpMember(SocialProvider.APPLE, APPLE_MEMBER_ID);
        String idToken = APPLE.idToken(builder -> builder.issuer(issuer));
        if (keysStatus != 200) {
            APPLE.respond(keysStatus, "{}");
        }

        assertThatThrownBy(() -> authService.login(appleCredential(idToken)))
            .isInstanceOfSatisfying(CustomException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
        assertThat(refreshTokenRepository.count()).isZero();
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
