package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import org.springframework.stereotype.Component;

/** DB를 읽지 않는다. 리프레시 토큰의 해지 여부는 저장한 로그인을 보는 쪽이 확인한다. */
@Component
public class TokenVerifier {

    private final JwtParser parser;

    public TokenVerifier(JwtProperties properties) {
        this.parser = Jwts.parser()
            .verifyWith(properties.signingKey())
            .build();
    }

    public Long verify(String token, TokenType type) {
        try {
            Claims claims = parser.parseSignedClaims(token).getPayload();

            if (!type.getClaim().equals(claims.get(TokenIssuer.TYPE, String.class))) {
                throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
            }

            return Long.valueOf(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            // 예외의 메시지와 원인에 토큰의 일부가 들어 있을 수 있어 담지 않는다.
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }
    }

}
