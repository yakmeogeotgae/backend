package com.yakmeogeotgae.auth.external;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.SocialTokenClient;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Header;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.ProtectedHeader;
import io.jsonwebtoken.security.Jwk;
import io.jsonwebtoken.security.JwkSet;
import io.jsonwebtoken.security.Jwks;
import java.net.http.HttpClient;
import java.security.Key;
import java.util.List;
import java.util.Set;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 앱이 Apple 로그인으로 받은 ID 토큰(JWT)을 확인한다. 서명은 Apple의 공개 키로, 발급자, 대상(앱 ID), 만료를 확인하고 {@code sub}를 돌려준다. 공개 키의 목록은 확인할
 * 때마다 조회한다. 이메일과 이름은 받지 않는다(MEM-12).
 */
@Component
public class AppleClient implements SocialTokenClient {

    private static final String KEYS_PATH = "/auth/keys";
    private static final String ISSUER = "https://appleid.apple.com";

    private final RestClient restClient;
    private final List<String> clientIds;

    public AppleClient(AppleProperties properties) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(properties.timeout()).build()
        );
        requestFactory.setReadTimeout(properties.timeout());

        this.restClient = RestClient.builder()
            .baseUrl(properties.apiBaseUrl())
            .requestFactory(requestFactory)
            .build();
        this.clientIds = properties.clientIds();
    }

    @Override
    public SocialProvider provider() {
        return SocialProvider.APPLE;
    }

    /** Apple 회원 ID를 돌려준다. 토큰을 확인하지 못하면 로그인이 필요하다고, Apple의 공개 키를 조회하지 못하면 쓸 수 없다고 거절한다. */
    @Override
    public String verify(String idToken) {
        Claims claims = parse(idToken);

        if (!isForThisApp(claims.getAudience()) || claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }

        return claims.getSubject();
    }

    // 확인 실패의 예외는 원인으로 남기지 않는다. jjwt의 메시지에 토큰의 내용이 들어갈 수 있다.
    private Claims parse(String idToken) {
        try {
            return Jwts.parser()
                .keyLocator(this::findKey)
                .requireIssuer(ISSUER)
                .build()
                .parseSignedClaims(idToken)
                .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }
    }

    private Key findKey(Header header) {
        if (!(header instanceof ProtectedHeader protectedHeader) || protectedHeader.getKeyId() == null) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }

        return fetchKeys().getKeys()
            .stream()
            .filter(jwk -> protectedHeader.getKeyId().equals(jwk.getId()))
            .findFirst()
            .map(Jwk::toKey)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED));
    }

    private JwkSet fetchKeys() {
        String body;
        try {
            body = restClient.get().uri(KEYS_PATH).retrieve().body(String.class);
        } catch (RestClientException e) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, e);
        }
        if (body == null) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
        }

        try {
            return Jwks.setParser().build().parse(body);
        } catch (RuntimeException e) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, e);
        }
    }

    private boolean isForThisApp(Set<String> audience) {
        return audience != null && audience.stream().anyMatch(clientIds::contains);
    }

}
