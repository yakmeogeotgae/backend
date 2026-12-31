package com.yakmeogeotgae.auth;

import com.yakmeogeotgae.auth.implement.KakaoConnectionClient;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class FakeKakaoConnectionClient implements KakaoConnectionClient {

    private final List<String> disconnections = new CopyOnWriteArrayList<>();
    private volatile ErrorCode failure;

    public void fail(ErrorCode errorCode) {
        this.failure = errorCode;
    }

    /** 연결 해제를 요청받은 카카오 회원번호. 실패한 요청도 들어 있다. */
    public List<String> disconnections() {
        return List.copyOf(disconnections);
    }

    void reset() {
        disconnections.clear();
        failure = null;
    }

    @Override
    public void disconnect(String kakaoMemberId) {
        disconnections.add(kakaoMemberId);
        ErrorCode currentFailure = failure;
        if (currentFailure != null) {
            throw new CustomException(currentFailure);
        }
    }

}
