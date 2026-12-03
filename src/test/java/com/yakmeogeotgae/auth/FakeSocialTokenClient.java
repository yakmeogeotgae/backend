package com.yakmeogeotgae.auth;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.SocialTokenClient;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 소셜 로그인 제공자 하나의 토큰 확인을 대신하는 fake. 확인해 줄 토큰을 테스트가 정하고, 받은 토큰을 기록한다. 정하지 않은 토큰은 제공자가 거절한 것으로 본다.
 *
 * <p>
 * HTTP와 제공자의 프로토콜은 외부 연동 계층의 테스트가 가짜 서버로 확인한다({@code KakaoClientTest}, {@code AppleClientTest}).
 */
public final class FakeSocialTokenClient implements SocialTokenClient {

    private final SocialProvider provider;
    private final Map<String, String> providerMemberIds = new ConcurrentHashMap<>();
    private final List<String> receivedTokens = new CopyOnWriteArrayList<>();
    private volatile ErrorCode failure;

    FakeSocialTokenClient(SocialProvider provider) {
        this.provider = provider;
    }

    /** 이 토큰을 이 제공자 회원 ID로 확인한다. */
    public void confirm(String providerToken, String providerMemberId) {
        providerMemberIds.put(providerToken, providerMemberId);
    }

    /** 모든 토큰을 이 오류로 거절한다. 제공자의 거절과 장애를 흉내 낸다. */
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
