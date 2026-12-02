package com.yakmeogeotgae.auth;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

/**
 * 카카오의 토큰 정보 조회를 대신하는 가짜 서버. 받은 요청의 {@code Authorization} 헤더를 기록한다. 테스트는 실제 카카오를 호출하지 않는다(`docs/testing.md`의 "대역").
 */
public final class FakeKakaoServer implements AutoCloseable {

    public static final String PATH = "/v1/user/access_token_info";

    private final HttpServer server;
    private final CountDownLatch release = new CountDownLatch(1);
    private final List<String> authorizations = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private volatile String body = tokenInfo(1001L, 12345L);
    private volatile boolean hanging;

    public FakeKakaoServer() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext(PATH, exchange -> {
            authorizations.add(exchange.getRequestHeaders().getFirst("Authorization"));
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

    public static String tokenInfo(long kakaoMemberId, long appId) {
        return "{\"id\":%d,\"expires_in\":7199,\"app_id\":%d}".formatted(kakaoMemberId, appId);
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

    /** 테스트마다 처음 상태로 돌린다: 정상 응답, 받은 요청 기록 없음. */
    public void reset() {
        this.status = 200;
        this.body = tokenInfo(1001L, 12345L);
        authorizations.clear();
    }

    public List<String> receivedAuthorizations() {
        return List.copyOf(authorizations);
    }

    @Override
    public void close() {
        release.countDown();
        server.stop(0);
    }

}
