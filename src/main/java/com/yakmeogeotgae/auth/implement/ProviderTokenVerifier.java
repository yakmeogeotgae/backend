package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** 앱이 소셜 SDK로 받은 토큰을 그 제공자의 클라이언트로 확인하고, 확인된 계정을 돌려준다. */
@Component
public class ProviderTokenVerifier {

    private final Map<SocialProvider, SocialTokenClient> clients;

    /** 모든 제공자에 클라이언트가 하나씩 있어야 한다. 빠지거나 겹치면 앱이 시작하지 못한다. */
    public ProviderTokenVerifier(List<SocialTokenClient> clients) {
        Map<SocialProvider, SocialTokenClient> byProvider = new EnumMap<>(SocialProvider.class);
        for (SocialTokenClient client : clients) {
            if (byProvider.putIfAbsent(client.provider(), client) != null) {
                throw new IllegalStateException("소셜 로그인 클라이언트가 둘입니다: " + client.provider());
            }
        }
        for (SocialProvider provider : SocialProvider.values()) {
            if (!byProvider.containsKey(provider)) {
                throw new IllegalStateException("소셜 로그인 클라이언트가 없습니다: " + provider);
            }
        }
        this.clients = byProvider;
    }

    public SocialIdentity verify(SocialProvider provider, String providerToken) {
        String providerMemberId = clients.get(provider).verify(providerToken);

        return new SocialIdentity(provider, providerMemberId);
    }

}
