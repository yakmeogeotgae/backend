package com.yakmeogeotgae.auth;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.UnaryOperator;

/**
 * Apple의 공개 키 목록 조회를 대신하는 가짜 서버. 테스트가 만든 RSA 키의 공개 키를 내려 주고, 같은 키로 서명한 ID 토큰을 만든다. 테스트는 실제 Apple을 호출하지
 * 않는다(`docs/testing.md`의 "대역").
 */
public final class FakeAppleServer implements AutoCloseable {

    public static final String PATH = "/auth/keys";
    public static final String ISSUER = "https://appleid.apple.com";
    public static final String CLIENT_ID = "com.yakmeogeotgae.app";
    public static final String KEY_ID = "apple-key-1";

    private final HttpServer server;
    private final KeyPair keyPair = Jwts.SIG.RS256.keyPair().build();
    private final CountDownLatch release = new CountDownLatch(1);
    private volatile int status = 200;
    private volatile String body = keySet(keyPair, KEY_ID);
    private volatile boolean hanging;

    public FakeAppleServer() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext(PATH, exchange -> {
            if (hanging) {
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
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

    public void respond(int status, String body) {
        this.status = status;
        this.body = body;
    }

    /** 요청을 받고 응답하지 않는다. {@link #close()}가 풀어 준다. */
    public void hang() {
        this.hanging = true;
    }

    /** 테스트마다 처음 상태로 돌린다: 정상 응답, 바로 답함. */
    public void reset() {
        this.status = 200;
        this.body = keySet(keyPair, KEY_ID);
        this.hanging = false;
    }

    @Override
    public void close() {
        release.countDown();
        server.stop(0);
    }

    private static String base64Url(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            bytes = Arrays.copyOfRange(bytes, 1, bytes.length);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

}
