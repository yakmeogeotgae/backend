package com.yakmeogeotgae.auth;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.SocialTokenClient;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class FakeSocialTokenClient implements SocialTokenClient {

    private final SocialProvider provider;
    private final Map<String, String> socialIds = new ConcurrentHashMap<>();
    private final List<String> receivedTokens = new CopyOnWriteArrayList<>();
    /** 받지 않은 nonce는 {@code null}로 남긴다. */
    private final List<String> receivedNonces = new CopyOnWriteArrayList<>();
    private volatile ErrorCode failure;

    FakeSocialTokenClient(SocialProvider provider) {
        this.provider = provider;
    }

    public void confirm(String providerToken, String socialId) {
        socialIds.put(providerToken, socialId);
    }

    public void fail(ErrorCode errorCode) {
        this.failure = errorCode;
    }

    public List<String> receivedTokens() {
        return List.copyOf(receivedTokens);
    }

    public List<String> receivedNonces() {
        return new ArrayList<>(receivedNonces);
    }

    void reset() {
        socialIds.clear();
        receivedTokens.clear();
        receivedNonces.clear();
        failure = null;
    }

    @Override
    public SocialProvider provider() {
        return provider;
    }

    @Override
    public String verify(String providerToken, String nonce) {
        receivedTokens.add(providerToken);
        receivedNonces.add(nonce);
        ErrorCode currentFailure = failure;
        if (currentFailure != null) {
            throw new CustomException(currentFailure);
        }
        String socialId = socialIds.get(providerToken);
        if (socialId == null) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }

        return socialId;
    }

}
