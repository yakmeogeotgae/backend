package com.yakmeogeotgae.auth.external;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.KakaoConnectionClient;
import com.yakmeogeotgae.auth.implement.SocialTokenClient;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.net.http.HttpClient;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class KakaoClient implements SocialTokenClient, KakaoConnectionClient {

    // 공백을 뺀 보이는 ASCII 문자. 헤더에 쓸 수 없는 값을 보내면 예외 메시지에 토큰 원문이 담겨 로그에 남는다.
    static final Pattern SENDABLE_TOKEN = Pattern.compile("[!-~]+");

    // 카카오가 이 앱과 연결되지 않은 사용자라고 답하는 오류 코드
    private static final int NOT_CONNECTED = -101;

    private final RestClient restClient;
    private final String appId;
    private final String adminKey;

    public KakaoClient(KakaoProperties properties) {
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
        this.appId = properties.appId();
        this.adminKey = properties.adminKey();
    }

    @Override
    public SocialProvider provider() {
        return SocialProvider.KAKAO;
    }

    @Override
    public String verify(String kakaoToken, String nonce) {
        if (!SENDABLE_TOKEN.matcher(kakaoToken).matches()) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }
        TokenInfo tokenInfo = fetch(kakaoToken);

        if (tokenInfo == null || tokenInfo.id() == null || tokenInfo.appId() == null) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
        }
        if (!appId.equals(tokenInfo.appId().toString())) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        }

        return tokenInfo.id().toString();
    }

    // 실패의 예외는 원인으로 남기지 않는다. 카카오의 오류 응답에 보낸 어드민 키가 들어 있는 경우가 있다.
    @Override
    public void disconnect(String kakaoMemberId) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("target_id_type", "user_id");
        form.add("target_id", kakaoMemberId);

        try {
            restClient.post()
                .uri("/v1/user/unlink")
                .header(HttpHeaders.AUTHORIZATION, "KakaoAK " + adminKey)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();
        } catch (HttpClientErrorException.Unauthorized e) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        } catch (RestClientException e) {
            if (!isAlreadyDisconnected(e)) {
                throw new CustomException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE);
            }
        }
    }

    private static boolean isAlreadyDisconnected(RestClientException e) {
        if (!(e instanceof HttpClientErrorException.BadRequest badRequest)) {
            return false;
        }

        try {
            KakaoError error = badRequest.getResponseBodyAs(KakaoError.class);

            return error != null && error.code() == NOT_CONNECTED;
        } catch (RestClientException unreadableBody) {
            return false;
        }
    }

    private TokenInfo fetch(String kakaoToken) {
        try {
            return restClient.get()
                .uri("/v1/user/access_token_info")
                .headers(headers -> headers.setBearerAuth(kakaoToken))
                .retrieve()
                .body(TokenInfo.class);
        } catch (HttpClientErrorException.Unauthorized e) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        } catch (RestClientException e) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, e);
        }
    }

    private record KakaoError(
        int code
    ) {

    }

    private record TokenInfo(
        Long id,
        @JsonProperty("app_id")
        Long appId
    ) {

    }

}
