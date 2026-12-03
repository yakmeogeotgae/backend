package com.yakmeogeotgae.auth.application;

import com.yakmeogeotgae.auth.application.dto.LoginCredential;
import com.yakmeogeotgae.auth.implement.ProviderTokenVerifier;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.SocialAccountManager;
import com.yakmeogeotgae.auth.implement.SocialIdentity;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 가입한 소셜 계정으로 로그인하고 서버 토큰을 발급한다. 소셜 서버를 기다리는 동안에는 트랜잭션을 열지 않는다. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final ProviderTokenVerifier providerTokenVerifier;
    private final SocialAccountManager socialAccountManager;
    private final RefreshTokenManager refreshTokenManager;

    public TokenResponse login(LoginCredential credential) {
        SocialIdentity identity = providerTokenVerifier.verify(credential.provider(), credential.providerToken());
        Long memberId = socialAccountManager.findMemberId(identity);
        TokenResponse tokens = refreshTokenManager.issue(memberId);

        log.info("[AuthService] 로그인 - memberId={}, provider={}", memberId, identity.provider());

        return tokens;
    }

}
