package com.yakmeogeotgae.auth.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.FakeKakaoServer;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class KakaoClientTest {

    private static final String APP_ID = "12345";

    private FakeKakaoServer kakao;

    @BeforeEach
    void startKakao() {
        kakao = new FakeKakaoServer();
    }

    @AfterEach
    void stopKakao() {
        kakao.close();
    }

    @Covers("15:AC-1")
    @Test
    void 유효한_카카오_토큰이면_카카오_회원_ID를_돌려주고_토큰은_헤더로만_보낸다() {
        kakao.respond(200, FakeKakaoServer.tokenInfo(98765L, 12345L));

        String providerMemberId = client(Duration.ofSeconds(3)).verify("kakao-token-1");

        assertThat(providerMemberId).isEqualTo("98765");
        assertThat(kakao.receivedAuthorizations()).containsExactly("Bearer kakao-token-1");
    }

    @Covers("15:AC-11")
    @Test
    void 카카오가_토큰이_유효하지_않다고_답하면_로그인이_필요하다고_거절한다() {
        kakao.respond(401, "{\"msg\":\"this access token does not exist\",\"code\":-401}");

        assertRejectedWith(ErrorCode.DEFAULT_UNAUTHENTICATED, Duration.ofSeconds(3));
    }

    @Covers("15:AC-12")
    @Test
    void 카카오가_알려_준_앱_ID가_이_앱의_ID와_다르면_로그인이_필요하다고_거절한다() {
        kakao.respond(200, FakeKakaoServer.tokenInfo(98765L, 99999L));

        assertRejectedWith(ErrorCode.DEFAULT_UNAUTHENTICATED, Duration.ofSeconds(3));
    }

    @Covers("15:AC-13")
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "500|{\"msg\":\"internal\",\"code\":-1}",
        "503|{}",
        "400|{\"msg\":\"invalid\",\"code\":-2}",
        "403|{\"msg\":\"forbidden\",\"code\":-3}",
        "200|not json",
        "200|{\"expires_in\":7199}",
        "200|{\"id\":98765}"
    })
    void 카카오가_토큰_오류가_아닌_오류로_답하거나_알_수_없는_본문을_주면_소셜_로그인을_쓸_수_없다고_거절한다(int status, String body) {
        kakao.respond(status, body);

        assertRejectedWith(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, Duration.ofSeconds(3));
    }

    @Covers("15:AC-22")
    @ParameterizedTest
    @ValueSource(strings = {"SECRET-한글-TOKEN", "SECRET with space", "SECRET\nline", "SECRET\ttab", "SECRET\u0000nul",
        " SECRET", "SECRET\u007Fdel"})
    void 공백_제어_문자_ASCII가_아닌_문자가_든_카카오_토큰은_카카오를_부르지_않고_로그인이_필요하다고_거절한다(String token) {
        assertThatThrownBy(() -> client(Duration.ofSeconds(3)).verify(token))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED);
                assertThat(e.getMessage()).doesNotContain("SECRET");
            });
        assertThat(kakao.receivedAuthorizations()).isEmpty();
    }

    @Covers("15:AC-22")
    @Test
    void 보이는_ASCII_문자만_든_카카오_토큰은_카카오에_묻는다() {
        assertThat(client(Duration.ofSeconds(3)).verify("aB3-_x.Y~z+/=9")).isEqualTo("1001");
        assertThat(client(Duration.ofSeconds(3)).verify("!abc~")).isEqualTo("1001");
        assertThat(kakao.receivedAuthorizations()).containsExactly("Bearer aB3-_x.Y~z+/=9", "Bearer !abc~");
    }

    @Covers("15:AC-13")
    @Test
    void 카카오에_연결하지_못하면_소셜_로그인을_쓸_수_없다고_거절한다() {
        kakao.close();

        assertRejectedWith(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, Duration.ofSeconds(3));
    }

    @Covers("15:AC-13")
    @Test
    void 카카오가_제한_시간_안에_답하지_않으면_소셜_로그인을_쓸_수_없다고_거절한다() {
        kakao.hang();

        assertRejectedWith(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, Duration.ofMillis(300));
    }

    @Covers("15:AC-13")
    @Test
    void 카카오의_응답_제한_시간은_설정이_없으면_3초다() {
        new ApplicationContextRunner().withUserConfiguration(BindingConfiguration.class)
            .withPropertyValues("kakao.app-id=" + APP_ID)
            .run(
                context -> assertThat(context.getBean(KakaoProperties.class).timeout()).isEqualTo(Duration.ofSeconds(3))
            );
    }

    private void assertRejectedWith(ErrorCode expected, Duration timeout) {
        assertThatThrownBy(() -> client(timeout).verify("kakao-token-1"))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(expected);
                assertThat(messagesOf(e)).doesNotContain("kakao-token-1");
            });
    }

    /** 예외와 그 원인들의 메시지를 이어 붙인다. 전역 예외 처리기가 원인까지 로그에 남기므로, 토큰 원문이 로그에 남는지 확인하는 데 쓴다. */
    private static String messagesOf(Throwable e) {
        StringBuilder messages = new StringBuilder();
        for (Throwable current = e; current != null; current = current.getCause()) {
            messages.append(current.getMessage()).append('\n');
        }
        return messages.toString();
    }

    private KakaoClient client(Duration timeout) {
        return new KakaoClient(new KakaoProperties(APP_ID, kakao.baseUrl(), timeout));
    }

    @Configuration
    @EnableConfigurationProperties(KakaoProperties.class)
    static class BindingConfiguration {

    }

}
