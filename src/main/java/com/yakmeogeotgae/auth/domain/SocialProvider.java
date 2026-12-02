package com.yakmeogeotgae.auth.domain;

import com.yakmeogeotgae.shared.error.CustomException;
import java.util.Arrays;

/** 소셜 로그인을 해 주는 외부 서비스. 다른 제공자는 더할 때 추가한다(MEM-1). */
public enum SocialProvider {

    KAKAO;

    public static SocialProvider from(String code) {
        return Arrays.stream(values())
            .filter(provider -> provider.name().equals(code))
            .findFirst()
            .orElseThrow(() -> CustomException.validation("provider", "지원하지 않는 소셜 로그인입니다."));
    }

}
