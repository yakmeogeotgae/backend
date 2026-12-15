package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.dto.result.AppleIdentity;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;

import com.yakmeogeotgae.shared.error.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 탈퇴는 이미 끝났으므로 해지하지 못해도 예외를 던지지 않는다(Apple TN3194). */
@Slf4j
@Component
@RequiredArgsConstructor
public class AppleTokenRevoker {

    private final AppleAuthorizationClient appleAuthorizationClient;

    /** 앱이 탈퇴할 때 Apple 로그인을 한 번 더 해서 받은 인가 코드와 ID 토큰으로 해지한다. */
    public void revoke(Long memberId, SocialIdentity unlinked, String authorizationCode, String identityToken) {
        if (!unlinked.isAppleAccount()) {
            return;
        }
        if (isBlank(authorizationCode) || isBlank(identityToken)) {
            log.warn("[AppleTokenRevoker] Apple 토큰 해지 건너뜀 - memberId={}, reason=인가 코드나 ID 토큰이 없음", memberId);
            return;
        }

        try {
            AppleIdentity identity = appleAuthorizationClient.identify(identityToken);
            if (!identity.isOf(unlinked)) {
                log.warn("[AppleTokenRevoker] Apple 토큰 해지 건너뜀 - memberId={}, reason=다른 Apple 계정", memberId);
                return;
            }
            appleAuthorizationClient.revoke(identity.clientId(), authorizationCode);
            log.info("[AppleTokenRevoker] Apple 토큰 해지 - memberId={}", memberId);
        } catch (CustomException e) {
            log.warn("[AppleTokenRevoker] Apple 토큰 해지 실패 - memberId={}, errorCode={}", memberId, e.getErrorCode());
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

}
