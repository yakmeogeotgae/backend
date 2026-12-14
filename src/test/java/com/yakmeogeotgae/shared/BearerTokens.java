package com.yakmeogeotgae.shared;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

public final class BearerTokens {

    private BearerTokens() {
    }

    /** 리프레시 토큰의 ID는 결과를 좌우하지 않는 값이다. */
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
