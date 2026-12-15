package com.yakmeogeotgae.auth.dto.result;

import lombok.AccessLevel;
import lombok.Builder;

/** 액세스 토큰이 가리키는 회원과 로그인. */
@Builder(access = AccessLevel.PRIVATE)
public record AccessTokenSubject(
    Long memberId,
    Long refreshTokenId
) {

    public static AccessTokenSubject of(Long memberId, Long refreshTokenId) {
        return AccessTokenSubject.builder()
            .memberId(memberId)
            .refreshTokenId(refreshTokenId)
            .build();
    }

}
