package com.yakmeogeotgae.auth;

import com.sun.net.httpserver.HttpExchange;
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

public final class FakeKakaoServer implements AutoCloseable {

    public static final String PATH = "/v1/user/access_token_info";
    public static final String UNLINK_PATH = "/v1/user/unlink";

    private final HttpServer server;
    private final CountDownLatch release = new CountDownLatch(1);
    private final List<String> authorizations = new CopyOnWriteArrayList<>();
    private final List<UnlinkRequest> unlinkRequests = new CopyOnWriteArrayList<>();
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
            respond(exchange);
        });
        server.createContext(UNLINK_PATH, exchange -> {
            unlinkRequests.add(UnlinkRequest.from(exchange));
            respond(exchange);
        });
        server.start();
    }

    private void respond(HttpExchange exchange) throws IOException {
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

    /** {@link #close()}가 풀어 준다. */
    public void hang() {
        this.hanging = true;
    }

    public List<String> receivedAuthorizations() {
        return List.copyOf(authorizations);
    }

    public List<UnlinkRequest> receivedUnlinkRequests() {
        return List.copyOf(unlinkRequests);
    }

    @Override
    public void close() {
        release.countDown();
        server.stop(0);
    }

    public record UnlinkRequest(
        String method,
        String authorization,
        String contentType,
        String body
    ) {

        private static UnlinkRequest from(HttpExchange exchange) throws IOException {
            return new UnlinkRequest(
                exchange.getRequestMethod(),
                exchange.getRequestHeaders().getFirst("Authorization"),
                exchange.getRequestHeaders().getFirst("Content-Type"),
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)
            );
        }

    }

}
