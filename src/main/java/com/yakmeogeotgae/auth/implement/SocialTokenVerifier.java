package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class SocialTokenVerifier {

    private final Map<SocialProvider, SocialTokenClient> clients;

    /** 클라이언트가 겹치거나 빠진 제공자가 있으면, 그 제공자의 로그인 요청이 올 때가 아니라 앱이 시작할 때 실패하게 한다. */
    public SocialTokenVerifier(List<SocialTokenClient> clients) {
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

    public SocialIdentity verify(SocialProvider provider, String providerToken, String nonce) {
        String socialId = clients.get(provider).verify(providerToken, nonce);

        return SocialIdentity.of(provider, socialId);
    }

}
