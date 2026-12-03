package com.yakmeogeotgae.auth.application;

import com.yakmeogeotgae.auth.application.dto.LoginCredential;
import com.yakmeogeotgae.auth.application.dto.LogoutRefreshToken;
import com.yakmeogeotgae.auth.application.dto.ReissueRefreshToken;
import com.yakmeogeotgae.auth.implement.ProviderTokenVerifier;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.SocialAccountReader;
import com.yakmeogeotgae.auth.implement.SocialIdentity;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.auth.implement.TokenVerifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 가입한 소셜 계정으로 로그인하고, 리프레시 토큰으로 서버 토큰을 재발급하고 로그아웃한다. 소셜 서버를 기다리는 동안에는 트랜잭션을 열지 않는다. */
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
