package com.yakmeogeotgae.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.auth.FakeAppleServer;
import com.yakmeogeotgae.auth.FakeKakaoServer;
import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.JwtProperties;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.member.application.dto.NewMemberProfile;
import com.yakmeogeotgae.member.application.dto.NewSignUpConsent;
import com.yakmeogeotgae.member.application.dto.NewSocialAccount;
import com.yakmeogeotgae.member.application.dto.SignUpResult;
import com.yakmeogeotgae.member.application.dto.UpdateMemberProfile;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@IntegrationTest
@RequiredArgsConstructor
class MemberServiceTest {

    private static final FakeKakaoServer KAKAO = new FakeKakaoServer();
    private static final FakeAppleServer APPLE = new FakeAppleServer();

    private final MemberService memberService;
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
    }

    @Covers({"19:AC-1", "R-AUTH-1"})
    @Test
    void Apple로_가입하면_제공자가_APPLE이고_회원_ID가_ID_토큰의_sub인_소셜_계정이_생긴다() {
        SignUpResult result = appleSignUp(APPLE.idToken("001234.apple-member.0001"));

        assertThat(memberRepository.count()).isEqualTo(1);
        assertThat(refreshTokenRepository.count()).isEqualTo(1);
        assertThat(socialAccountRepository.findAll()).singleElement().satisfies(account -> {
            assertThat(account.getMemberId()).isEqualTo(result.member().getId());
            assertThat(account.getProvider()).isEqualTo(SocialProvider.APPLE);
            assertThat(account.getProviderMemberId()).isEqualTo("001234.apple-member.0001");
        });
        assertThat(KAKAO.receivedAuthorizations()).isEmpty();
    }

    @Covers({"19:AC-3", "R-AUTH-1"})
    @Test
    void 카카오로_가입한_사람이_Apple로_가입하면_새_회원이_생기고_카카오_회원과_소셜_계정은_그대로다() {
        SignUpResult kakao = signUp("kakao-token-1", "콩이 누나", ProfileIcon.ICON_1);

        SignUpResult apple = appleSignUp(APPLE.idToken("001234.apple-member.0001"));

        assertThat(apple.member().getId()).isNotEqualTo(kakao.member().getId());
        assertThat(memberRepository.count()).isEqualTo(2);
        assertThat(saved(kakao.member().getId()).getNickname().value()).isEqualTo("콩이 누나");
        assertThat(socialAccountRepository.findAll())
            .extracting(SocialAccount::getMemberId, SocialAccount::getProvider, SocialAccount::getProviderMemberId)
            .containsExactlyInAnyOrder(
                tuple(kakao.member().getId(), SocialProvider.KAKAO, "1001"),
                tuple(apple.member().getId(), SocialProvider.APPLE, "001234.apple-member.0001")
            );
    }

    @Covers({"19:AC-4", "R-MEMBER-1"})
    @Test
    void Apple이_ID_토큰을_확인해_주지_않으면_로그인이_필요하다고_거절하고_아무것도_저장하지_않는다() {
        String idToken = APPLE.idToken(builder -> builder.issuer("https://evil.example.com"));

        assertThatThrownBy(() -> appleSignUp(idToken)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED)
        );
        assertNothingSaved();
    }

    @Covers({"19:AC-6", "R-MEMBER-1"})
    @Test
    void Apple의_공개_키를_조회하지_못하면_쓸_수_없다고_거절하고_아무것도_저장하지_않는다() {
        String idToken = APPLE.idToken("001234.apple-member.0001");
        APPLE.respond(500, "{}");

        assertThatThrownBy(() -> appleSignUp(idToken)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AUTH_PROVIDER_UNAVAILABLE)
        );
        assertNothingSaved();
    }

    @Covers({"15:AC-1", "15:AC-2", "R-MEMBER-1"})
    @Test
    void 가입하면_회원과_소셜_계정과_리프레시_토큰이_하나씩_저장되고_토큰과_회원이_돌아온다() {
        KAKAO.respond(200, FakeKakaoServer.tokenInfo(98765L, 12345L));

        SignUpResult result = signUp("kakao-token-1", "  콩이   누나  ", ProfileIcon.ICON_2);

        Member member = memberRepository.findAll().getFirst();
        assertThat(memberRepository.count()).isEqualTo(1);
        assertThat(member.getNickname().value()).isEqualTo("콩이 누나");
        assertThat(member.getProfileIcon()).isEqualTo(ProfileIcon.ICON_2);
        SocialAccount socialAccount = socialAccountRepository.findAll().getFirst();
        assertThat(socialAccountRepository.count()).isEqualTo(1);
        assertThat(socialAccount.getMemberId()).isEqualTo(member.getId());
        assertThat(socialAccount.getProviderMemberId()).isEqualTo("98765");
        assertThat(refreshTokenRepository.count()).isEqualTo(1);
        assertThat(refreshTokenRepository.findAll().getFirst().getMemberId()).isEqualTo(member.getId());
        assertThat(result.member().getId()).isEqualTo(member.getId());
        assertThat(result.member().getNickname().value()).isEqualTo("콩이 누나");
        assertThat(result.member().getProfileIcon()).isEqualTo(ProfileIcon.ICON_2);
        assertThat(result.tokens().accessToken()).isNotBlank();
        assertThat(result.tokens().refreshToken()).isNotBlank();
        assertThat(KAKAO.receivedAuthorizations()).containsExactly("Bearer kakao-token-1");
    }

    @Covers({"15:AC-16", "38:AC-3"})
    @Test
    void 액세스_토큰은_가입한_회원과_저장된_리프레시_토큰을_가리킨다() {
        SignUpResult result = signUp("kakao-token-1", "콩이 누나", ProfileIcon.ICON_1);

        Claims claims = parse(result.tokens().accessToken());
        RefreshToken refreshToken = refreshTokenRepository.findAll().getFirst();
        assertThat(claims.getSubject()).isEqualTo(result.member().getId().toString());
        assertThat(claims.get("rid", String.class)).isEqualTo(refreshToken.getId().toString());
    }

    @Covers("15:AC-18")
    @Test
    void 리프레시_토큰은_원문이_아닌_해시만_저장한다() {
        SignUpResult result = signUp("kakao-token-1", "콩이 누나", ProfileIcon.ICON_1);

        String stored = refreshTokenRepository.findAll().getFirst().getRefreshTokenHash();
        assertThat(stored).isEqualTo(TokenHasher.hash(result.tokens().refreshToken()));
        assertThat(stored).isNotEqualTo(result.tokens().refreshToken());
    }

    @Covers("15:AC-5")
    @Test
    void 다른_회원과_같은_닉네임으로도_가입한다() {
        KAKAO.respond(200, FakeKakaoServer.tokenInfo(1001L, 12345L));
        signUp("kakao-token-1", "콩이 누나", ProfileIcon.ICON_1);
        KAKAO.respond(200, FakeKakaoServer.tokenInfo(1002L, 12345L));

        signUp("kakao-token-2", "콩이 누나", ProfileIcon.ICON_1);

        assertThat(memberRepository.count()).isEqualTo(2);
    }

    @Covers({"15:AC-10", "R-MEMBER-1"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "KAKAO|ㅋㅋ|ICON_1|true|true|true",
        "KAKAO|콩이 누나|ICON_1|false|true|true",
        "KAKAO|콩이 누나|ICON_1|true|false|true",
        "KAKAO|콩이 누나|ICON_1|true|true|false"
    })
    void 요청의_값이_규칙에_맞지_않으면_카카오를_부르지_않고_아무것도_저장하지_않는다(
        SocialProvider provider,
        String nickname,
        ProfileIcon icon,
        boolean terms,
        boolean privacy,
        boolean age
    ) {
        NewSignUpConsent consent = NewSignUpConsent.of(terms, privacy, age);
        NewSocialAccount social = NewSocialAccount.of(provider, "kakao-token-1");
        NewMemberProfile profile = NewMemberProfile.of(nickname, icon);

        assertThatThrownBy(() -> memberService.signUp(consent, social, profile)).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED)
        );
        assertThat(KAKAO.receivedAuthorizations()).isEmpty();
        assertNothingSaved();
    }

    @Covers({"15:AC-11", "15:AC-12", "15:AC-13", "R-MEMBER-1"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "401|{}|DEFAULT_UNAUTHENTICATED",
        "200|{\"id\":1001,\"app_id\":99999}|DEFAULT_UNAUTHENTICATED",
        "500|{}|AUTH_PROVIDER_UNAVAILABLE"
    })
    void 카카오가_토큰을_확인해_주지_않으면_아무것도_저장하지_않는다(int status, String body, ErrorCode expected) {
        KAKAO.respond(status, body);

        assertThatThrownBy(() -> signUp("kakao-token-1", "콩이 누나", ProfileIcon.ICON_1))
            .isInstanceOfSatisfying(CustomException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
        assertNothingSaved();
    }

    @Covers({"15:AC-14", "R-AUTH-1"})
    @Test
    void 이미_가입한_카카오_계정으로_가입하면_거절하고_기존_회원은_바뀌지_않는다() {
        signUp("kakao-token-1", "콩이 누나", ProfileIcon.ICON_1);

        assertThatThrownBy(() -> signUp("kakao-token-1", "다른 이름", ProfileIcon.ICON_3))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEMBER_ALREADY_SIGNED_UP)
            );
        assertThat(memberRepository.count()).isEqualTo(1);
        assertThat(memberRepository.findAll().getFirst().getNickname().value()).isEqualTo("콩이 누나");
        assertThat(socialAccountRepository.count()).isEqualTo(1);
        assertThat(refreshTokenRepository.count()).isEqualTo(1);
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

    @Covers("18:AC-1")
    @Test
    void 두_값을_모두_다르게_보내면_둘_다_저장된다() {
        Long memberId = saveMember().getId();

        Member updated = memberService.updateMember(memberId, UpdateMemberProfile.of("누나", ProfileIcon.ICON_3));

        assertProfile(updated, "누나", ProfileIcon.ICON_3);
        assertProfile(saved(memberId), "누나", ProfileIcon.ICON_3);
    }

    @Covers("18:AC-2")
    @ParameterizedTest
    @CsvSource({"누나, ICON_1", "콩이 누나, ICON_3"})
    void 한_값만_다르게_보내면_그_값만_바뀐다(String nickname, ProfileIcon profileIcon) {
        Long memberId = saveMember().getId();

        memberService.updateMember(memberId, UpdateMemberProfile.of(nickname, profileIcon));

        assertProfile(saved(memberId), nickname, profileIcon);
    }

    @Covers("18:AC-3")
    @Test
    void 지금과_같은_두_값을_보내면_지금의_회원을_돌려준다() {
        Long memberId = saveMember().getId();

        Member updated = memberService.updateMember(memberId, UpdateMemberProfile.of("콩이 누나", ProfileIcon.ICON_1));

        assertProfile(updated, "콩이 누나", ProfileIcon.ICON_1);
        assertProfile(saved(memberId), "콩이 누나", ProfileIcon.ICON_1);
    }

    @Covers("18:AC-4")
    @Test
    void 앞뒤_공백과_연속한_공백이_있는_닉네임은_정리해_저장한다() {
        Long memberId = saveMember().getId();

        Member updated = memberService.updateMember(memberId, UpdateMemberProfile.of("  콩이   형  ", ProfileIcon.ICON_1));

        assertThat(updated.getNickname().value()).isEqualTo("콩이 형");
        assertThat(saved(memberId).getNickname().value()).isEqualTo("콩이 형");
    }

    @Covers("18:AC-5")
    @ParameterizedTest
    @ValueSource(ints = {1, 30})
    void 닉네임이_1자나_30자면_바꾼다(int length) {
        Long memberId = saveMember().getId();
        String nickname = "가".repeat(length);

        memberService.updateMember(memberId, UpdateMemberProfile.of(nickname, ProfileIcon.ICON_1));

        assertThat(saved(memberId).getNickname().value()).isEqualTo(nickname);
    }

    @Covers("18:AC-5")
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 닉네임이_0자나_31자면_거절하고_기존_닉네임을_유지한다(String nickname) {
        Long memberId = saveMember().getId();

        assertRejected(memberId, UpdateMemberProfile.of(nickname, ProfileIcon.ICON_1), "nickname");

        assertProfile(saved(memberId), "콩이 누나", ProfileIcon.ICON_1);
    }

    @Covers("18:AC-9")
    @ParameterizedTest
    @CsvSource({"누나!, ICON_3, nickname"})
    void 두_값_중_하나가_규칙에_어긋나면_거절하고_둘_다_바꾸지_않는다(String nickname, ProfileIcon profileIcon, String field) {
        Long memberId = saveMember().getId();

        assertRejected(memberId, UpdateMemberProfile.of(nickname, profileIcon), field);

        assertProfile(saved(memberId), "콩이 누나", ProfileIcon.ICON_1);
    }

    @Covers("18:AC-10")
    @Test
    void 없는_회원의_정보를_바꾸면_리소스를_찾을_수_없다고_거절한다() {
        assertNotFound(9999L);
    }

    @Covers("18:AC-10")
    @Test
    void 삭제된_회원의_정보를_바꾸면_리소스를_찾을_수_없다고_거절하고_바꾸지_않는다() {
        Member member = saveMember();
        member.delete(LocalDateTime.of(2026, 12, 3, 9, 0));
        Long memberId = memberRepository.saveAndFlush(member).getId();

        assertNotFound(memberId);

        assertProfile(saved(memberId), "콩이 누나", ProfileIcon.ICON_1);
    }

    private SignUpResult signUp(String providerToken, String nickname, ProfileIcon icon) {
        return memberService.signUp(
            NewSignUpConsent.of(true, true, true),
            NewSocialAccount.of(SocialProvider.KAKAO, providerToken),
            NewMemberProfile.of(nickname, icon)
        );
    }

    private SignUpResult appleSignUp(String idToken) {
        return memberService.signUp(
            NewSignUpConsent.of(true, true, true),
            NewSocialAccount.of(SocialProvider.APPLE, idToken),
            NewMemberProfile.of("콩이 누나", ProfileIcon.ICON_1)
        );
    }

    private Claims parse(String token) {
        return Jwts.parser()
            .verifyWith(Keys.hmacShaKeyFor(jwtProperties.secret().getBytes(StandardCharsets.UTF_8)))
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    private void assertNothingSaved() {
        assertThat(memberRepository.count()).isZero();
        assertThat(socialAccountRepository.count()).isZero();
        assertThat(refreshTokenRepository.count()).isZero();
    }

    private void assertRejected(Long memberId, UpdateMemberProfile profile, String field) {
        assertThatThrownBy(() -> memberService.updateMember(memberId, profile))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
                assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly(field);
            });
    }

    private void assertNotFound(Long memberId) {
        assertThatThrownBy(() -> memberService.updateMember(memberId, UpdateMemberProfile.of("누나", ProfileIcon.ICON_1)))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    // 정보 변경 테스트는 이 처음 프로필에서 무엇이 바뀌었는지, 그대로인지를 확인한다.
    private Member saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member()
                .nickname("콩이 누나")
                .profileIcon(ProfileIcon.ICON_1)
                .create()
        );
    }

    private Member saved(Long memberId) {
        return memberRepository.findById(memberId).orElseThrow();
    }

    private void assertProfile(Member member, String nickname, ProfileIcon profileIcon) {
        assertThat(member.getNickname().value()).isEqualTo(nickname);
        assertThat(member.getProfileIcon()).isEqualTo(profileIcon);
    }

}
