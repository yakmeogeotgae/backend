package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class SocialTokenVerifierTest {

    @Test
    void 토큰과_nonce를_제공자의_클라이언트에_넘기고_확인한_소셜_식별자로_소셜_계정을_돌려준다() {
        List<FakeClient> clients = clientsOfAllProviders();
        SocialTokenVerifier verifier = new SocialTokenVerifier(List.copyOf(clients));

        for (FakeClient client : clients) {
            SocialIdentity identity = verifier
                .verify(client.provider(), "token-" + client.provider(), "nonce-" + client.provider());

            assertThat(identity).isEqualTo(new SocialIdentity(client.provider(), "member-of-" + client.provider()));
            assertThat(client.receivedTokens).containsExactly("token-" + client.provider());
            assertThat(client.receivedNonces).containsExactly("nonce-" + client.provider());
        }
    }

    private static List<FakeClient> clientsOfAllProviders() {
        return Arrays.stream(SocialProvider.values()).map(FakeClient::new).toList();
    }

    private static final class FakeClient implements SocialTokenClient {

        private final SocialProvider provider;
        private final List<String> receivedTokens = new ArrayList<>();
        private final List<String> receivedNonces = new ArrayList<>();

        private FakeClient(SocialProvider provider) {
            this.provider = provider;
        }

        @Override
        public SocialProvider provider() {
            return provider;
        }

        @Override
        public String verify(String providerToken, String nonce) {
            receivedTokens.add(providerToken);
            receivedNonces.add(nonce);
            return "member-of-" + provider;
        }

    }

}
