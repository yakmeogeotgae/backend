package com.yakmeogeotgae.auth.implement;

import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import java.time.Clock;
import java.util.Date;
import org.springframework.stereotype.Component;

/** 서버가 발급한 토큰을 서명, 만료, 종류로 확인한다. DB를 읽지 않는다. 리프레시 토큰의 해지 여부는 저장한 로그인을 보는 쪽이 확인한다(ADR-0009). */
@Component
public class TokenVerifier {

    private final JwtParser parser;
    private final Clock clock;

    public TokenVerifier(JwtProperties properties, Clock clock) {
        this.clock = clock;
        this.parser = Jwts.parser()
            .verifyWith(properties.signingKey())
            .clock(() -> Date.from(clock.instant()))
            .build();
    }

    /** 유효한 액세스 토큰이면 회원 ID를 돌려준다. 어떤 이유로든 거절하면 토큰을 담지 않은 예외를 던진다. */
    public Long verifyAccessToken(String token) {
        return verify(token, TokenIssuer.ACCESS_TYPE);
    }

    /** 유효한 리프레시 토큰이면 회원 ID를 돌려준다. 거절은 {@link #verifyAccessToken}과 같다. */
    public Long verifyRefreshToken(String token) {
        return verify(token, TokenIssuer.REFRESH_TYPE);
    }

    private Long verify(String token, String type) {
        try {
            Claims claims = parser.parseSignedClaims(token).getPayload();

            if (!type.equals(claims.get(TokenIssuer.TYPE, String.class)) || isExpired(claims)) {
                throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
            }

            return Long.valueOf(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            // 예외의 메시지와 원인에 토큰의 일부가 들어 있을 수 있어 담지 않는다.
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }
    }

    /** jjwt는 만료 시각 정각까지 받는다. RFC 7519는 현재 시각이 만료 시각보다 앞서야 한다고 하므로 정각부터 거절한다. */
    private boolean isExpired(Claims claims) {
        Date expiration = claims.getExpiration();

        // 만료 시각이 없는 토큰은 영원히 유효해지므로 거절한다.
        return expiration == null || !clock.instant().isBefore(expiration.toInstant());
    }

}
