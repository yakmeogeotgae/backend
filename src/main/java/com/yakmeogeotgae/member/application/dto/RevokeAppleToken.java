package com.yakmeogeotgae.member.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

/** 탈퇴할 때 Apple 토큰의 해지에 쓰는 값. 앱이 Apple 로그인을 한 번 더 해서 받는다. 두 값 모두 없을 수 있다. */
@Builder(access = AccessLevel.PRIVATE)
public record RevokeAppleToken(
    String authorizationCode,
    String identityToken
) {

    public static RevokeAppleToken of(String authorizationCode, String identityToken) {
        return RevokeAppleToken.builder()
            .authorizationCode(authorizationCode)
            .identityToken(identityToken)
            .build();
    }

}
