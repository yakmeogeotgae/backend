package com.yakmeogeotgae.auth;

import com.yakmeogeotgae.auth.implement.AppleAuthorizationClient;
import com.yakmeogeotgae.auth.implement.AppleIdentity;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Apple 토큰의 해지를 대신하는 fake. 확인해 줄 ID 토큰을 테스트가 정하고, 받은 ID 토큰과 해지 요청을 기록한다. 정하지 않은 ID 토큰은 Apple이 거절한 것으로 본다.
 *
 * <p>
 * HTTP와 Apple의 프로토콜은 외부 연동 계층의 테스트가 가짜 서버로 확인한다({@code AppleClientRevocationTest}).
 */
public final class FakeAppleAuthorizationClient implements AppleAuthorizationClient {

    private final Map<String, AppleIdentity> identities = new ConcurrentHashMap<>();
    private final List<String> identifiedTokens = new CopyOnWriteArrayList<>();
    private final List<Revocation> revocations = new CopyOnWriteArrayList<>();
    private volatile ErrorCode identifyFailure;
    private volatile ErrorCode revokeFailure;

    /** 이 ID 토큰을 이 계정과 앱 ID로 확인한다. */
    public void confirm(String identityToken, String appleMemberId, String clientId) {
        identities.put(identityToken, new AppleIdentity(appleMemberId, clientId));
    }

    /** 모든 ID 토큰의 확인을 이 오류로 거절한다. */
    public void failIdentify(ErrorCode errorCode) {
        this.identifyFailure = errorCode;
    }

    /** 모든 해지를 이 오류로 실패시킨다. 해지 요청은 기록한다. */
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

    /** 받은 해지 요청. */
    public record Revocation(
        String clientId,
        String authorizationCode
    ) {

    }

}
