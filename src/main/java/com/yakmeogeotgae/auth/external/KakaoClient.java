package com.yakmeogeotgae.auth.external;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.SocialTokenClient;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.net.http.HttpClient;
import java.util.regex.Pattern;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** 카카오의 토큰 정보 조회로 앱이 보낸 카카오 토큰을 확인한다. 이메일과 프로필은 받지 않는다(MEM-11, MEM-12). */
@Component
public class KakaoClient implements SocialTokenClient {

    private static final String TOKEN_INFO_PATH = "/v1/user/access_token_info";
    // 공백을 뺀 보이는 ASCII 문자. 헤더에 쓸 수 없는 값을 보내면 예외 메시지에 토큰 원문이 담겨 로그에 남는다.
    private static final Pattern SENDABLE_TOKEN = Pattern.compile("[!-~]+");

    private final RestClient restClient;
    private final String appId;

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
    }

    @Override
    public SocialProvider provider() {
        return SocialProvider.KAKAO;
    }

    /** 카카오 회원 ID를 돌려준다. 토큰이 유효하지 않거나 다른 앱의 토큰이면 로그인이 필요하다고, 카카오에 문제가 있으면 쓸 수 없다고 거절한다. */
    @Override
    public String verify(String kakaoToken) {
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

    private TokenInfo fetch(String kakaoToken) {
        try {
            return restClient.get()
                .uri(TOKEN_INFO_PATH)
                .headers(headers -> headers.setBearerAuth(kakaoToken))
                .retrieve()
                .body(TokenInfo.class);
        } catch (HttpClientErrorException.Unauthorized e) {
            throw new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED);
        } catch (RestClientException e) {
            throw new CustomException(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, e);
        }
    }

    private record TokenInfo(
        Long id,
        @JsonProperty("app_id")
        Long appId
    ) {

    }

}
