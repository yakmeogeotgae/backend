package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.infrastructure.KakaoClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 앱이 소셜 SDK로 받은 토큰을 제공자에게 확인하고, 확인된 계정을 돌려준다. */
@Component
@RequiredArgsConstructor
public class ProviderTokenVerifier {

    private final KakaoClient kakaoClient;

    public SocialIdentity verify(String provider, String providerToken) {
        SocialProvider socialProvider = SocialProvider.from(provider);
        String providerMemberId = switch (socialProvider) {
            case KAKAO -> kakaoClient.verify(providerToken);
        };

        return new SocialIdentity(socialProvider, providerMemberId);
    }

}
