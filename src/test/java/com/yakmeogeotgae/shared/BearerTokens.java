package com.yakmeogeotgae.shared;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** 컨트롤러 테스트의 요청에 {@code .with()}로 토큰을 넣는 도우미. */
public final class BearerTokens {

    private BearerTokens() {
    }

    /** 서버의 발급기로 만든 그 회원의 액세스 토큰. 리프레시 토큰의 ID는 결과를 좌우하지 않는 값이다. */
    public static RequestPostProcessor accessTokenOf(TokenIssuer tokenIssuer, Long memberId) {
        return bearer(tokenIssuer.issueAccessToken(memberId, 11L));
    }

    public static RequestPostProcessor bearer(String token) {
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            return request;
        };
    }

}
