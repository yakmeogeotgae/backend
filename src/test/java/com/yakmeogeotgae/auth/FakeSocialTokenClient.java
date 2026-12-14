package com.yakmeogeotgae.auth;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.SocialTokenClient;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class FakeSocialTokenClient implements SocialTokenClient {

    private final SocialProvider provider;
    private final Map<String, String> providerMemberIds = new ConcurrentHashMap<>();
    private final List<String> receivedTokens = new CopyOnWriteArrayList<>();
    private volatile ErrorCode failure;

    FakeSocialTokenClient(SocialProvider provider) {
        this.provider = provider;
    }

    public void confirm(String providerToken, String providerMemberId) {
        providerMemberIds.put(providerToken, providerMemberId);
    }

    public void fail(ErrorCode errorCode) {
        this.failure = errorCode;
    }

    public List<String> receivedTokens() {
        return List.copyOf(receivedTokens);
    }

    void reset() {
        providerMemberIds.clear();
        receivedTokens.clear();
        failure = null;
    }

    @Override
    public SocialProvider provider() {
        return provider;
    }

    @Override
    public String verify(String providerToken) {
        receivedTokens.add(providerToken);
        ErrorCode currentFailure = failure;
        if (currentFailure != null) {
            throw new CustomException(currentFailure);
        }
        String providerMemberId = providerMemberIds.get(providerToken);
        if (providerMemberId == null) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }

        return providerMemberId;
    }

}
