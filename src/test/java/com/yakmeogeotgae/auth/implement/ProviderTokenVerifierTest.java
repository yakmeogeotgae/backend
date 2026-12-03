package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.shared.Covers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProviderTokenVerifierTest {

    @Test
    void 제공자의_클라이언트가_확인한_회원_ID로_소셜_계정을_돌려준다() {
        List<FakeClient> clients = clientsForAllProviders();
        ProviderTokenVerifier verifier = new ProviderTokenVerifier(List.copyOf(clients));

        for (FakeClient client : clients) {
            SocialIdentity identity = verifier.verify(client.provider(), "token-" + client.provider());

            assertThat(identity).isEqualTo(new SocialIdentity(client.provider(), "member-of-" + client.provider()));
            assertThat(client.receivedTokens).containsExactly("token-" + client.provider());
        }
    }

    @Test
    void 다른_제공자의_클라이언트는_부르지_않는다() {
        List<FakeClient> clients = clientsForAllProviders();
        ProviderTokenVerifier verifier = new ProviderTokenVerifier(List.copyOf(clients));
        SocialProvider target = SocialProvider.values()[0];

        verifier.verify(target, "token");

        assertThat(clients).filteredOn(client -> client.provider() != target)
            .allSatisfy(client -> assertThat(client.receivedTokens).isEmpty());
    }

    @Covers("19:AC-12")
    @Test
    void 클라이언트가_없는_제공자가_있으면_만들지_못한다() {
        List<FakeClient> clients = clientsForAllProviders();
        clients.removeLast();

        assertThatThrownBy(() -> new ProviderTokenVerifier(List.copyOf(clients)))
            .isInstanceOf(IllegalStateException.class);
    }

    @Covers("19:AC-12")
    @Test
    void 같은_제공자의_클라이언트가_둘이면_만들지_못한다() {
        List<FakeClient> clients = clientsForAllProviders();
        clients.add(new FakeClient(SocialProvider.values()[0]));

        assertThatThrownBy(() -> new ProviderTokenVerifier(List.copyOf(clients)))
            .isInstanceOf(IllegalStateException.class);
    }

    private static List<FakeClient> clientsForAllProviders() {
        return new ArrayList<>(Arrays.stream(SocialProvider.values()).map(FakeClient::new).toList());
    }

    /** 받은 토큰을 기록하고, 제공자 이름으로 만든 회원 ID를 돌려준다. */
    private static final class FakeClient implements SocialTokenClient {

        private final SocialProvider provider;
        private final List<String> receivedTokens = new ArrayList<>();

        private FakeClient(SocialProvider provider) {
            this.provider = provider;
        }

        @Override
        public SocialProvider provider() {
            return provider;
        }

        @Override
        public String verify(String providerToken) {
            receivedTokens.add(providerToken);
            return "member-of-" + provider;
        }

    }

}
