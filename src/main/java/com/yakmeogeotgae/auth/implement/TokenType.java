package com.yakmeogeotgae.auth.implement;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TokenType {

    ACCESS("access"),
    REFRESH("refresh");

    /** 이미 발급한 토큰에 담긴 값이라, 바꾸면 그 토큰을 모두 거절하게 된다. */
    private final String claim;

}
