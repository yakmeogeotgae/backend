package com.yakmeogeotgae.auth.domain;

/** 로그아웃이나 해지로 로그인이 끝났다. 만료는 알리지 않는다. */
public record RefreshTokenEnded(Long refreshTokenId) {
}
