package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.auth.domain.SocialProvider;

/** 소셜 로그인 제공자 하나의 토큰 확인. 외부 연동 계층이 제공자마다 구현한다(ADR-0010). */
public interface SocialTokenClient {

    SocialProvider provider();

    /**
     * 앱이 소셜 SDK로 받은 토큰을 확인하고 제공자 회원 ID를 돌려준다. 토큰이 유효하지 않으면 {@code DEFAULT_UNAUTHENTICATED}, 제공자를 쓸 수 없으면
     * {@code AUTH_PROVIDER_UNAVAILABLE}로 거절한다.
     */
    String verify(String providerToken);

}
