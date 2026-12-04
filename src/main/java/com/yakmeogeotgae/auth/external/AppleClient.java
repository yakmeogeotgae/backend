package com.yakmeogeotgae.auth.external;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.AppleAuthorizationClient;
import com.yakmeogeotgae.auth.implement.AppleIdentity;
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
import java.security.PrivateKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 앱이 Apple 로그인으로 받은 ID 토큰(JWT)을 확인한다. 서명은 Apple의 공개 키로, 발급자, 대상(앱 ID), 만료를 확인하고 {@code sub}를 돌려준다. 공개 키의 목록은 확인할
 * 때마다 조회한다. 이메일과 이름은 받지 않는다(MEM-12).
 *
 * <p>
 * 탈퇴할 때는 인가 코드를 Apple 토큰으로 바꾸고 받은 Apple 리프레시 토큰을 해지한다. 두 요청의 클라이언트 시크릿은 요청마다 만든다. Apple의 토큰은 저장하지 않는다.
 */
@Component
public class AppleClient implements SocialTokenClient, AppleAuthorizationClient {

    private static final String KEYS_PATH = "/auth/keys";
    private static final String TOKEN_PATH = "/auth/token";
    private static final String REVOKE_PATH = "/auth/revoke";
    private static final String ISSUER = "https://appleid.apple.com";
    private static final Duration CLIENT_SECRET_LIFETIME = Duration.ofMinutes(5);

    private final RestClient restClient;
    private final List<String> clientIds;
    private final String teamId;
    private final String keyId;
    private final PrivateKey signingKey;

    public AppleClient(AppleProperties properties) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
            HttpClient.newBuilder()
                .connectTimeout(properties.timeout())
                .build()
        );
        requestFactory.setReadTimeout(properties.timeout());

        this.restClient = RestClient.builder()
            .baseUrl(properties.apiBaseUrl())
            .requestFactory(requestFactory)
            .build();
        this.clientIds = properties.clientIds();
        this.teamId = properties.teamId();
        this.keyId = properties.keyId();
        this.signingKey = properties.signingKey();
    }

    @Override
    public SocialProvider provider() {
        return SocialProvider.APPLE;
    }

    /** Apple 회원 ID를 돌려준다. 토큰을 확인하지 못하면 로그인이 필요하다고, Apple의 공개 키를 조회하지 못하면 쓸 수 없다고 거절한다. */
    @Override
    public String verify(String idToken) {
        return identify(idToken).appleMemberId();
    }

    @Override
    public AppleIdentity identify(String identityToken) {
        Claims claims = parse(identityToken);
        String clientId = clientIdOf(claims.getAudience());

        if (clientId == null || claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }

        return new AppleIdentity(claims.getSubject(), clientId);
    }

    @Override
    public void revoke(String clientId, String authorizationCode) {
        String appleRefreshToken = exchange(clientId, authorizationCode);

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret(clientId));
        form.add("token", appleRefreshToken);
        form.add("token_type_hint", "refresh_token");
        post(REVOKE_PATH, form, Void.class);
    }

    private String exchange(String clientId, String authorizationCode) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret(clientId));
        form.add("code", authorizationCode);
        form.add("grant_type", "authorization_code");
        TokenResponse response = post(TOKEN_PATH, form, TokenResponse.class);

        if (response == null || response.refreshToken() == null || response.refreshToken().isBlank()) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
        }

        return response.refreshToken();
    }

    // Apple의 4xx 거절은 원인으로 남기지 않는다. 그 응답에는 요청한 값에 대한 Apple의 판단이 들어 있다. 5xx와 연결 실패는 원인으로 남긴다.
    private <T> T post(String path, MultiValueMap<String, String> form, Class<T> responseType) {
        try {
            return restClient.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(responseType);
        } catch (HttpClientErrorException e) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        } catch (RestClientException e) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, e);
        }
    }

    private String clientSecret(String clientId) {
        Instant now = Instant.now();
        return Jwts.builder()
            .header()
            .keyId(keyId)
            .and()
            .issuer(teamId)
            .subject(clientId)
            .audience()
            .add(ISSUER)
            .and()
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(CLIENT_SECRET_LIFETIME)))
            .signWith(signingKey, Jwts.SIG.ES256)
            .compact();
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

    private String clientIdOf(Set<String> audience) {
        if (audience == null) {
            return null;
        }
        return audience.stream().filter(clientIds::contains).findFirst().orElse(null);
    }

    private record TokenResponse(
        @JsonProperty("refresh_token")
        String refreshToken
    ) {

    }

}
