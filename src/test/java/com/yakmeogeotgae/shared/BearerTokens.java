package com.yakmeogeotgae.shared;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import java.time.LocalDateTime;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

public final class BearerTokens {

    private BearerTokens() {
    }

    public static RequestPostProcessor accessTokenOf(TokenIssuer tokenIssuer, Long memberId) {
        return bearer(tokenIssuer.issueAccessToken(memberId, LocalDateTime.now()));
    }

    public static RequestPostProcessor bearer(String token) {
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            return request;
        };
    }

}
