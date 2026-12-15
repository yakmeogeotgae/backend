package com.yakmeogeotgae.auth;

import com.yakmeogeotgae.auth.dto.result.AppleIdentity;
import com.yakmeogeotgae.auth.implement.AppleAuthorizationClient;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class FakeAppleAuthorizationClient implements AppleAuthorizationClient {

    private final Map<String, AppleIdentity> identities = new ConcurrentHashMap<>();
    private final List<String> identifiedTokens = new CopyOnWriteArrayList<>();
    private final List<Revocation> revocations = new CopyOnWriteArrayList<>();
    private volatile ErrorCode identifyFailure;
    private volatile ErrorCode revokeFailure;

    public void confirm(String identityToken, String appleMemberId, String clientId) {
        identities.put(identityToken, new AppleIdentity(appleMemberId, clientId));
    }

    public void failIdentify(ErrorCode errorCode) {
        this.identifyFailure = errorCode;
    }

    public void failRevoke(ErrorCode errorCode) {
        this.revokeFailure = errorCode;
    }

    public List<String> identifiedTokens() {
        return List.copyOf(identifiedTokens);
    }

    public List<Revocation> revocations() {
        return List.copyOf(revocations);
    }

    void reset() {
        identities.clear();
        identifiedTokens.clear();
        revocations.clear();
        identifyFailure = null;
        revokeFailure = null;
    }

    @Override
    public AppleIdentity identify(String identityToken) {
        identifiedTokens.add(identityToken);
        ErrorCode currentFailure = identifyFailure;
        if (currentFailure != null) {
            throw new CustomException(currentFailure);
        }
        AppleIdentity identity = identities.get(identityToken);
        if (identity == null) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }

        return identity;
    }

    @Override
    public void revoke(String clientId, String authorizationCode) {
        revocations.add(new Revocation(clientId, authorizationCode));
        ErrorCode currentFailure = revokeFailure;
        if (currentFailure != null) {
            throw new CustomException(currentFailure);
        }
    }

    public record Revocation(
        String clientId,
        String authorizationCode
    ) {

    }

}
