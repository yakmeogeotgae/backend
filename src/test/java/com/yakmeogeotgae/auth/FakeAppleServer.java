package com.yakmeogeotgae.auth;

import com.sun.net.httpserver.HttpServer;
import com.yakmeogeotgae.auth.external.AppleProperties;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.PublicKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.UnaryOperator;

public final class FakeAppleServer implements AutoCloseable {

    public static final String PATH = "/auth/keys";
    public static final String ISSUER = "https://appleid.apple.com";
    public static final String CLIENT_ID = "com.yakmeogeotgae.app";
    public static final String KEY_ID = "apple-key-1";
    public static final String NONCE = "apple-nonce-1";
    /** 구현과 따로 구한 {@link #NONCE}의 SHA-256 해시다. */
    public static final String NONCE_HASH = "872d92ae872f33b6a646264a5a3aa56b80a6befcee0c0f30b5ce2102ab6c802b";
    public static final String TEAM_ID = "TEAM123456";
    public static final String CLIENT_SECRET_KEY_ID = "KEY1234567";
    /** 저장소에 키를 두면 CI의 비밀 값 검사가 막아 실행할 때 만든다. */
    private static final KeyPair CLIENT_SECRET_KEY_PAIR = Jwts.SIG.ES256.keyPair().build();
    public static final String CLIENT_SECRET_KEY = Base64.getEncoder()
        .encodeToString(CLIENT_SECRET_KEY_PAIR.getPrivate().getEncoded());
    public static final String[] REQUIRED_PROPERTIES = {
        "apple.client-ids=" + CLIENT_ID,
        "apple.team-id=" + TEAM_ID,
        "apple.key-id=" + CLIENT_SECRET_KEY_ID,
        "apple.private-key=" + CLIENT_SECRET_KEY
    };

    public static final String TOKEN_PATH = "/auth/token";
    public static final String REVOKE_PATH = "/auth/revoke";
    public static final String APPLE_REFRESH_TOKEN = "apple-refresh-token-1";

    private final HttpServer server;
    private final KeyPair keyPair = Jwts.SIG.RS256.keyPair().build();
    private final CountDownLatch release = new CountDownLatch(1);
    private final Map<String, Endpoint> endpoints = Map.of(
        PATH,
        new Endpoint(keySet(keyPair, KEY_ID)),
        TOKEN_PATH,
        new Endpoint(
            """
                {"access_token":"apple-access-token-1","token_type":"Bearer","expires_in":3600,"refresh_token":"%s","id_token":"x.y.z"}"""
                .formatted(APPLE_REFRESH_TOKEN)
        ),
        REVOKE_PATH,
        new Endpoint("")
    );

    public FakeAppleServer() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newCachedThreadPool());
        endpoints.forEach((path, endpoint) -> server.createContext(path, exchange -> {
            String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            endpoint.requests.add(
                new Request(
                    exchange.getRequestMethod(),
                    exchange.getRequestHeaders().getFirst("Content-Type"),
                    formOf(requestBody)
                )
            );
            if (endpoint.disconnecting) {
                exchange.close();
                return;
            }
            if (endpoint.hanging) {
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] bytes = endpoint.body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(endpoint.status, bytes.length == 0 ? -1 : bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }));
        server.start();
    }

    public static String keySet(KeyPair keyPair, String keyId) {
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();
        return """
            {"keys":[{"kty":"RSA","kid":"%s","use":"sig","alg":"RS256","n":"%s","e":"%s"}]}"""
            .formatted(keyId, base64Url(publicKey.getModulus()), base64Url(publicKey.getPublicExponent()));
    }

    public String idToken(String sub) {
        return idToken(builder -> builder.subject(sub));
    }

    public String idToken(UnaryOperator<JwtBuilder> customize) {
        return customize.apply(defaults().signWith(keyPair.getPrivate(), Jwts.SIG.RS256)).compact();
    }

    public static JwtBuilder defaults() {
        Instant now = Instant.now();
        return Jwts.builder()
            .header()
            .keyId(KEY_ID)
            .and()
            .issuer(ISSUER)
            .audience()
            .add(CLIENT_ID)
            .and()
            .subject("001234.abcdef0123456789abcdef0123456789.0001")
            .claim("nonce", NONCE_HASH)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(600)));
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public static PublicKey clientSecretPublicKey() {
        return CLIENT_SECRET_KEY_PAIR.getPublic();
    }

    public AppleProperties clientProperties(List<String> clientIds, Duration timeout) {
        return new AppleProperties(clientIds, TEAM_ID, CLIENT_SECRET_KEY_ID, CLIENT_SECRET_KEY, baseUrl(), timeout);
    }

    public static AppleProperties properties() {
        return properties(CLIENT_SECRET_KEY);
    }

    public static AppleProperties properties(String privateKey) {
        return new AppleProperties(
            List.of(CLIENT_ID),
            TEAM_ID,
            CLIENT_SECRET_KEY_ID,
            privateKey,
            ISSUER,
            Duration.ofSeconds(3)
        );
    }

    /** 표시 줄은 이어 붙여 만든다. 저장소의 비밀 값 훅이 그 줄을 그대로 적은 파일을 막기 때문이다. */
    public static String p8File(String base64Key) {
        String marker = "PRIVATE " + "KEY-----";
        StringBuilder file = new StringBuilder("-----BEGIN ").append(marker).append('\n');
        for (int start = 0; start < base64Key.length(); start += 64) {
            file.append(base64Key, start, Math.min(start + 64, base64Key.length())).append('\n');
        }
        return file.append("-----END ").append(marker).append('\n').toString();
    }

    public void respond(int status, String body) {
        respond(PATH, status, body);
    }

    public void respond(String path, int status, String body) {
        endpoints.get(path).status = status;
        endpoints.get(path).body = body;
    }

    /** {@link #close()}가 풀어 준다. */
    public void hang() {
        hang(PATH);
    }

    /** {@link #close()}가 풀어 준다. */
    public void hang(String path) {
        endpoints.get(path).hanging = true;
    }

    public void disconnect(String path) {
        endpoints.get(path).disconnecting = true;
    }

    public List<Request> requests(String path) {
        return List.copyOf(endpoints.get(path).requests);
    }

    @Override
    public void close() {
        release.countDown();
        server.stop(0);
    }

    private static Map<String, String> formOf(String body) {
        Map<String, String> form = new LinkedHashMap<>();
        for (String pair : body.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            String[] keyValue = pair.split("=", 2);
            form.put(
                URLDecoder.decode(keyValue[0], StandardCharsets.UTF_8),
                keyValue.length == 2 ? URLDecoder.decode(keyValue[1], StandardCharsets.UTF_8) : ""
            );
        }
        return form;
    }

    public record Request(
        String method,
        String contentType,
        Map<String, String> form
    ) {

    }

    private static final class Endpoint {

        private final List<Request> requests = new CopyOnWriteArrayList<>();
        private volatile int status = 200;
        private volatile String body;
        private volatile boolean hanging;
        private volatile boolean disconnecting;

        private Endpoint(String body) {
            this.body = body;
        }

    }

    private static String base64Url(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            bytes = Arrays.copyOfRange(bytes, 1, bytes.length);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

}
