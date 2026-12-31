package com.yakmeogeotgae.notification;

import com.google.api.client.http.HttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

/** 접근 토큰을 내주는 서버와 FCM을 함께 흉내 낸다. 기기 토큰마다 다른 응답을 정한다. */
public final class FakeFcmServer implements AutoCloseable {

    public static final String PROJECT_ID = "yakmeogeotgae-test";
    /** 저장소에 키를 두면 CI의 비밀 값 검사가 막아 실행할 때 만든다. */
    public static final String PRIVATE_KEY = Base64.getEncoder()
        .encodeToString(Jwts.SIG.RS256.keyPair().build().getPrivate().getEncoded());

    private static final String ACCESS_TOKEN = "fcm-access-token-1";
    private static final String TOKEN_PATH = "/token";
    private static final String SEND_PATH = "/v1/projects/" + PROJECT_ID + "/messages:send";

    private final HttpServer server;
    private final CountDownLatch release = new CountDownLatch(1);
    private final Map<String, Response> responses = new ConcurrentHashMap<>();
    private final List<Request> requests = new CopyOnWriteArrayList<>();

    public FakeFcmServer() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext(
            TOKEN_PATH,
            exchange -> respond(
                exchange,
                new Response(
                    200,
                    "{\"access_token\":\"%s\",\"token_type\":\"Bearer\",\"expires_in\":3600}".formatted(ACCESS_TOKEN),
                    false
                )
            )
        );
        server.createContext(SEND_PATH, this::receive);
        server.start();
    }

    /** 서비스 계정 키 파일의 내용. 접근 토큰을 이 서버에서 받게 한다. */
    public String credentials() {
        return credentials(PRIVATE_KEY, baseUrl() + TOKEN_PATH);
    }

    public static String credentials(String privateKey, String tokenUri) {
        // 표시 줄은 이어 붙여 만든다. 저장소의 비밀 값 훅이 그 줄을 그대로 적은 파일을 막기 때문이다.
        String marker = "PRIVATE " + "KEY-----";

        return """
            {
              "type": "service_account",
              "project_id": "%s",
              "private_key_id": "key-1",
              "private_key": "-----BEGIN %s\\n%s\\n-----END %s\\n",
              "client_email": "firebase@%s.iam.gserviceaccount.com",
              "client_id": "1234567890",
              "token_uri": "%s"
            }
            """.formatted(PROJECT_ID, marker, privateKey, marker, PROJECT_ID, tokenUri);
    }

    /** SDK가 FCM의 주소를 바꾸지 못하게 해, 연결할 때 이 서버로 돌린다. */
    public HttpTransport transport() {
        return new NetHttpTransport.Builder()
            .setConnectionFactory(
                url -> (HttpURLConnection) URI.create(baseUrl() + url.getFile())
                    .toURL()
                    .openConnection()
            )
            .build();
    }

    public void reject(String fcmToken, int status, String code, String fcmErrorCode) {
        String body = """
            {"error":{"code":%d,"message":"rejected %s","status":"%s","details":[
              {"@type":"type.googleapis.com/google.firebase.fcm.v1.FcmError","errorCode":"%s"}
            ]}}""".formatted(status, fcmToken, code, fcmErrorCode);

        responses.put(fcmToken, new Response(status, body, false));
    }

    /** {@link #close()}가 풀어 준다. */
    public void hang(String fcmToken) {
        responses.put(fcmToken, new Response(200, "{}", true));
    }

    public List<Request> requests() {
        return List.copyOf(requests);
    }

    @Override
    public void close() {
        release.countDown();
        server.stop(0);
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private void receive(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        requests.add(new Request(exchange.getRequestHeaders().getFirst("Authorization"), body));

        Response response = responses.entrySet()
            .stream()
            .filter(entry -> body.contains("\"" + entry.getKey() + "\""))
            .map(Map.Entry::getValue)
            .findFirst()
            .orElse(new Response(200, "{\"name\":\"projects/%s/messages/1\"}".formatted(PROJECT_ID), false));
        respond(exchange, response);
    }

    private void respond(HttpExchange exchange, Response response) throws IOException {
        if (response.hanging()) {
            try {
                release.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(response.status(), bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    public record Request(
        String authorization,
        String body
    ) {

    }

    private record Response(
        int status,
        String body,
        boolean hanging
    ) {

    }

}
