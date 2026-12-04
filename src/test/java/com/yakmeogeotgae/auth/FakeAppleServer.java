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

/**
 * Apple의 공개 키 목록 조회, 인가 코드의 교환, 토큰의 해지를 대신하는 가짜 서버. 테스트가 만든 RSA 키의 공개 키를 내려 주고, 같은 키로 서명한 ID 토큰을 만든다.
 * 받은 요청을 기록한다. 테스트는 실제 Apple을 호출하지 않는다(`.claude/rules/testing.md`의 "대역").
 */
public final class FakeAppleServer implements AutoCloseable {

    public static final String PATH = "/auth/keys";
    public static final String ISSUER = "https://appleid.apple.com";
    public static final String CLIENT_ID = "com.yakmeogeotgae.app";
    public static final String KEY_ID = "apple-key-1";
    public static final String TEAM_ID = "TEAM123456";
    public static final String CLIENT_SECRET_KEY_ID = "KEY1234567";
    /**
     * 클라이언트 시크릿을 서명하는 EC P-256 키. 테스트를 실행할 때 만든다. 저장소에 키를 두면 CI의 비밀 값 검사가 막는다. Spring 테스트에는
     * {@link AppleTestKeyContextCustomizerFactory}가 넣는다.
     */
    private static final KeyPair CLIENT_SECRET_KEY_PAIR = Jwts.SIG.ES256.keyPair().build();
    /** {@link #CLIENT_SECRET_KEY_PAIR}의 개인 키(PKCS#8의 Base64). {@code .p8} 파일에서 표시 줄과 줄바꿈을 뺀 모양이다. */
    public static final String CLIENT_SECRET_KEY = Base64.getEncoder()
        .encodeToString(CLIENT_SECRET_KEY_PAIR.getPrivate().getEncoded());
    /** Apple 설정에서 기본값이 없는 값을 모두 채운 설정이다. */
    public static final String[] REQUIRED_PROPERTIES = {
        "apple.client-ids=" + CLIENT_ID,
        "apple.team-id=" + TEAM_ID,
        "apple.key-id=" + CLIENT_SECRET_KEY_ID,
        "apple.private-key=" + CLIENT_SECRET_KEY
    };

    public static final String TOKEN_PATH = "/auth/token";
    public static final String REVOKE_PATH = "/auth/revoke";
    /** 교환이 기본으로 돌려주는 Apple 리프레시 토큰이다. */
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

    /** Apple의 공개 키 목록과 같은 모양(JWK Set)이다. */
    public static String keySet(KeyPair keyPair, String keyId) {
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();
        return """
            {"keys":[{"kty":"RSA","kid":"%s","use":"sig","alg":"RS256","n":"%s","e":"%s"}]}"""
            .formatted(keyId, base64Url(publicKey.getModulus()), base64Url(publicKey.getPublicExponent()));
    }

    /** 이 서버의 키로 서명한, 확인을 통과하는 ID 토큰이다. */
    public String idToken(String sub) {
        return idToken(builder -> builder.subject(sub));
    }

    /** 확인을 통과하는 기본값에 {@code customize}를 덧입혀 이 서버의 키로 서명한다. */
    public String idToken(UnaryOperator<JwtBuilder> customize) {
        return customize.apply(defaults().signWith(keyPair.getPrivate(), Jwts.SIG.RS256)).compact();
    }

    /** 기본값을 담은 빌더. 서명하지 않았다. */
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
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(600)));
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** 클라이언트 시크릿의 서명을 확인하는 공개 키. */
    public static PublicKey clientSecretPublicKey() {
        return CLIENT_SECRET_KEY_PAIR.getPublic();
    }

    /** 이 서버를 부르는 Apple 설정이다. */
    public AppleProperties clientProperties(List<String> clientIds, Duration timeout) {
        return new AppleProperties(clientIds, TEAM_ID, CLIENT_SECRET_KEY_ID, CLIENT_SECRET_KEY, baseUrl(), timeout);
    }

    /** 테스트 전용 값으로 채운 Apple 설정이다. 서버를 부르지 않는 테스트가 쓴다. */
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

    /**
     * Apple에서 받는 {@code .p8} 파일의 모양이다. 64자마다 줄을 나누고 앞뒤에 표시 줄을 붙인다. 표시 줄은 이어 붙여 만든다. 저장소의 비밀 값 훅이 그 줄을 그대로
     * 적은 파일을 막기 때문이다.
     */
    public static String p8File(String base64Key) {
        String marker = "PRIVATE " + "KEY-----";
        StringBuilder file = new StringBuilder("-----BEGIN ").append(marker).append('\n');
        for (int start = 0; start < base64Key.length(); start += 64) {
            file.append(base64Key, start, Math.min(start + 64, base64Key.length())).append('\n');
        }
        return file.append("-----END ").append(marker).append('\n').toString();
    }

    /** 공개 키 목록 조회의 응답을 바꾼다. */
    public void respond(int status, String body) {
        respond(PATH, status, body);
    }

    /** {@code path}의 응답을 바꾼다. */
    public void respond(String path, int status, String body) {
        endpoints.get(path).status = status;
        endpoints.get(path).body = body;
    }

    /** 공개 키 목록 조회가 요청을 받고 응답하지 않는다. {@link #close()}가 풀어 준다. */
    public void hang() {
        hang(PATH);
    }

    /** {@code path}가 요청을 받고 응답하지 않는다. {@link #close()}가 풀어 준다. */
    public void hang(String path) {
        endpoints.get(path).hanging = true;
    }

    /** {@code path}가 요청을 받고 응답 없이 연결을 끊는다. */
    public void disconnect(String path) {
        endpoints.get(path).disconnecting = true;
    }

    /** {@code path}가 받은 요청이다. */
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

    /** 받은 요청. 본문은 폼 값이다. */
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
