package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RefreshTokenManager {

    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenIssuer tokenIssuer;

    /**
     * 리프레시 토큰을 저장하고 서버 토큰 둘을 발급한다. 액세스 토큰이 리프레시 토큰의 ID를 담아서, 리프레시 토큰의 해시를 먼저 저장한다. 리프레시 토큰의 원문은 저장하지 않는다.
     */
    public TokenResponse issue(Long memberId) {
        String refreshToken = tokenIssuer.issueRefreshToken(memberId);
        RefreshToken saved = refreshTokenRepository.save(
            RefreshToken.issue(memberId, TokenHasher.hash(refreshToken))
        );
        String accessToken = tokenIssuer.issueAccessToken(memberId, saved.getId());

        return TokenResponse.of(accessToken, refreshToken);
    }

}
