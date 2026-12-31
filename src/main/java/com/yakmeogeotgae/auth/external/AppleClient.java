package com.yakmeogeotgae.auth.external;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.result.AppleIdentity;
import com.yakmeogeotgae.auth.implement.AppleAuthorizationClient;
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
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class AppleClient implements SocialTokenClient, AppleAuthorizationClient {

    private static final String ISSUER = "https://appleid.apple.com";
    private static final Duration CLIENT_SECRET_LIFETIME = Duration.ofMinutes(5);

    private final RestClient restClient;
    private final List<String> clientIds;
    private final String teamId;
    private final String keyId;
    private final PrivateKey signingKey;
    private volatile Set<Jwk<?>> publicKeys = Set.of();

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

    @Override
    public String verify(String idToken, String nonce) {
        if (nonce == null || nonce.isBlank()) {
            throw CustomException.validation("nonce", "Apple 로그인에는 nonce가 필요합니다.");
        }
        Claims claims = parse(idToken);

        if (!sha256(nonce).equals(claims.get("nonce"))) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }

        return identityOf(claims).socialId();
    }

    @Override
    public AppleIdentity identify(String identityToken) {
        return identityOf(parse(identityToken));
    }

    private AppleIdentity identityOf(Claims claims) {
        String clientId = clientIdOf(claims.getAudience());

        if (clientId == null || claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }

        return AppleIdentity.of(claims.getSubject(), clientId);
    }

    @Override
    public void revoke(String clientId, String authorizationCode) {
        String appleRefreshToken = exchange(clientId, authorizationCode);

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret(clientId));
        form.add("token", appleRefreshToken);
        form.add("token_type_hint", "refresh_token");
        post("/auth/revoke", form, Void.class);
    }

    private String exchange(String clientId, String authorizationCode) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret(clientId));
        form.add("code", authorizationCode);
        form.add("grant_type", "authorization_code");
        TokenResponse response = post("/auth/token", form, TokenResponse.class);

        if (response == null || response.refreshToken() == null || response.refreshToken().isBlank()) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
        }

        return response.refreshToken();
    }

    // Apple의 4xx 거절은 원인으로 남기지 않는다. 그 응답에는 요청한 값에 대한 Apple의 판단이 들어 있다.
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

        String publicKeyId = protectedHeader.getKeyId();
        Optional<Key> keptKey = findIn(publicKeys, publicKeyId);

        if (keptKey.isPresent()) {
            return keptKey.get();
        }

        Set<Jwk<?>> fetchedKeys = fetchKeys().getKeys();
        publicKeys = fetchedKeys;

        return findIn(fetchedKeys, publicKeyId)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED));
    }

    private static Optional<Key> findIn(Set<Jwk<?>> keys, String publicKeyId) {
        return keys.stream()
            .filter(jwk -> publicKeyId.equals(jwk.getId()))
            .findFirst()
            .map(Jwk::toKey);
    }

    private JwkSet fetchKeys() {
        String body;
        try {
            body = restClient.get().uri("/auth/keys").retrieve().body(String.class);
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

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // 자바는 SHA-256을 반드시 제공한다.
            throw new IllegalStateException(e);
        }
    }

    private record TokenResponse(
        @JsonProperty("refresh_token")
        String refreshToken
    ) {

    }

}
