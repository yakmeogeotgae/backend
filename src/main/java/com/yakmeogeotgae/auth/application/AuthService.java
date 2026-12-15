package com.yakmeogeotgae.auth.application;

import com.yakmeogeotgae.auth.dto.command.LoginCredential;
import com.yakmeogeotgae.auth.dto.command.LogoutRefreshToken;
import com.yakmeogeotgae.auth.dto.command.ReissueRefreshToken;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.auth.implement.ProviderTokenVerifier;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.SocialAccountReader;
import com.yakmeogeotgae.auth.implement.TokenVerifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 소셜 서버를 기다리는 동안에는 트랜잭션을 열지 않는다. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final ProviderTokenVerifier providerTokenVerifier;
    private final SocialAccountReader socialAccountReader;
    private final RefreshTokenManager refreshTokenManager;
    private final TokenVerifier tokenVerifier;

    public TokenResponse login(LoginCredential credential) {
        SocialIdentity identity = providerTokenVerifier.verify(credential.provider(), credential.providerToken());
        Long memberId = socialAccountReader.findMemberId(identity);
        TokenResponse tokens = refreshTokenManager.issue(memberId);

        log.info("[AuthService] 로그인 - memberId={}, provider={}", memberId, identity.provider());

        return tokens;
    }

    public TokenResponse reissue(ReissueRefreshToken reissue) {
        Long memberId = tokenVerifier.verifyRefreshToken(reissue.refreshToken());
        TokenResponse tokens = refreshTokenManager.reissue(reissue.refreshToken());

        log.info("[AuthService] 토큰 재발급 - memberId={}", memberId);

        return tokens;
    }

    public void logout(LogoutRefreshToken logout) {
        refreshTokenManager.logout(logout.refreshToken());
    }

}
