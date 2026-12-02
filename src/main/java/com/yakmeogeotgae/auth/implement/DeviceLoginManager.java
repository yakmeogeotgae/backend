package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.DeviceLogin;
import com.yakmeogeotgae.auth.infrastructure.DeviceLoginRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DeviceLoginManager {

    private final DeviceLoginRepository deviceLoginRepository;
    private final TokenIssuer tokenIssuer;

    /**
     * 기기 로그인을 시작하고 서버 토큰 둘을 발급한다. 액세스 토큰이 기기 로그인의 ID를 담아서, 리프레시 토큰의 해시를 먼저 저장한다. 리프레시 토큰의 원문은 저장하지 않는다.
     */
    public TokenResponse start(Long memberId) {
        String refreshToken = tokenIssuer.issueRefreshToken(memberId);
        DeviceLogin deviceLogin = deviceLoginRepository.save(
            DeviceLogin.start(memberId, TokenHasher.hash(refreshToken))
        );
        String accessToken = tokenIssuer.issueAccessToken(memberId, deviceLogin.getId());

        return TokenResponse.of(accessToken, refreshToken);
    }

}
