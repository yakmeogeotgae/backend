package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.shared.error.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 탈퇴는 이미 끝났으므로 연결을 해제하지 못해도 예외를 던지지 않는다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class KakaoDisconnector {

    private final KakaoConnectionClient kakaoConnectionClient;

    public void disconnect(Long memberId, SocialIdentity unlinked) {
        if (!unlinked.isKakaoAccount()) {
            return;
        }

        try {
            kakaoConnectionClient.disconnect(unlinked.socialId());
            log.info("[KakaoDisconnector] 카카오 연결 해제 - memberId={}", memberId);
        } catch (CustomException e) {
            log.warn("[KakaoDisconnector] 카카오 연결 해제 실패 - memberId={}, errorCode={}", memberId, e.getErrorCode());
        }
    }

}
