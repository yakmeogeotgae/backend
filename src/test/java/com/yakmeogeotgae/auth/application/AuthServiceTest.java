package com.yakmeogeotgae.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.auth.FakeSocialTokenClients;
import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.domain.SocialAccount;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.command.LoginCredential;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class AuthServiceTest {

    private static final String KAKAO_MEMBER_ID = "98765";

    private final AuthService authService;
    private final MemberRepository memberRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final FakeSocialTokenClients providers;

    @BeforeEach
    void confirmToken() {
        providers.kakao().confirm("kakao-token-1", KAKAO_MEMBER_ID);
    }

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
        assertThat(providers.kakao().receivedNonces()).containsExactly("nonce-1", "nonce-1");
    }

    private Long signedUpMember() {
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        socialAccountRepository.saveAndFlush(SocialAccount.link(memberId, SocialProvider.KAKAO, KAKAO_MEMBER_ID));

        return memberId;
    }

    private TokenResponse login(String providerToken) {
        return authService.login(LoginCredential.of(SocialProvider.KAKAO, providerToken, "nonce-1"));
    }

}
