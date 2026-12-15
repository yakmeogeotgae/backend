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

/** DB를 읽지 않는다. 리프레시 토큰의 해지 여부는 저장한 로그인을 보는 쪽이 확인한다. */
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

    public Long verifyAccessToken(String token) {
        Long memberId = verify(token, TokenIssuer.ACCESS_TYPE);

        return memberId;
    }

    public Long verifyRefreshToken(String token) {
        Long memberId = verify(token, TokenIssuer.REFRESH_TYPE);

        return memberId;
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
