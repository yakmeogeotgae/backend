package com.yakmeogeotgae.auth.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.FakeKakaoServer;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class KakaoClientTest {

    private static final String APP_ID = "12345";
    private static final String ADMIN_KEY = "test-only-kakao-admin-key";

    private FakeKakaoServer kakao;

    @BeforeEach
    void startKakao() {
        kakao = new FakeKakaoServer();
    }

    @AfterEach
    void stopKakao() {
        kakao.close();
    }

    @Test
    void 유효한_카카오_토큰이면_함께_받은_nonce와_관계없이_소셜_식별자를_돌려주고_토큰은_헤더로만_보낸다() {
        kakao.respond(200, FakeKakaoServer.tokenInfo(98765L, 12345L));

        String socialId = client(Duration.ofSeconds(3)).verify("kakao-token-1", "nonce-1");

        assertThat(socialId).isEqualTo("98765");
        assertThat(kakao.receivedAuthorizations()).containsExactly("Bearer kakao-token-1");
    }

    @Covers({"15:AC-11", "21:AC-7"})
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
        "400|{\"msg\":\"invalid\",\"code\":-2}",
        "200|not json",
        "200|{\"id\":98765}"
    })
    void 카카오가_토큰_오류가_아닌_오류로_답하거나_알_수_없는_본문을_주면_소셜_로그인을_쓸_수_없다고_거절한다(int status, String body) {
        kakao.respond(status, body);

        assertRejectedWith(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, Duration.ofSeconds(3));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SECRET-한글-TOKEN", "SECRET with space", "SECRET\nline", "SECRET\u007Fdel"})
    void 공백_제어_문자_ASCII가_아닌_문자가_든_카카오_토큰은_카카오를_부르지_않고_거절하고_보이는_ASCII_문자만_들면_묻는다(String token) {
        assertThatThrownBy(() -> client(Duration.ofSeconds(3)).verify(token, null))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_UNAUTHENTICATED);
                assertThat(e.getMessage()).doesNotContain("SECRET");
            });
        assertThat(kakao.receivedAuthorizations()).isEmpty();

        assertThat(client(Duration.ofSeconds(3)).verify("!aB3-_x.Y~z+/=9~", null)).isEqualTo("1001");
        assertThat(kakao.receivedAuthorizations()).containsExactly("Bearer !aB3-_x.Y~z+/=9~");
    }

    @Covers("15:AC-13")
    @Test
    void 카카오가_제한_시간_안에_답하지_않으면_소셜_로그인을_쓸_수_없다고_거절한다() {
        kakao.hang();

        assertRejectedWith(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, Duration.ofMillis(300));
    }

    @Test
    void 연결_해제는_어드민_키를_헤더로_카카오_회원번호를_폼으로_보낸다(CapturedOutput output) {
        kakao.respond(200, "{\"id\":98765}");

        client(Duration.ofSeconds(3)).disconnect("98765");

        assertThat(kakao.receivedUnlinkRequests()).singleElement().satisfies(request -> {
            assertThat(request.method()).isEqualTo("POST");
            assertThat(request.authorization()).isEqualTo("KakaoAK " + ADMIN_KEY);
            assertThat(request.contentType()).startsWith("application/x-www-form-urlencoded");
            assertThat(request.body().split("&"))
                .containsExactlyInAnyOrder("target_id_type=user_id", "target_id=98765");
        });
        assertThat(output.getAll()).doesNotContain(ADMIN_KEY);
    }

    @Test
    void 카카오가_이미_끊긴_연결이라고_답하면_해제한_것으로_본다(CapturedOutput output) {
        kakao.respond(400, "{\"msg\":\"NotRegisteredUserException\",\"code\":-101}");

        assertThatCode(() -> client(Duration.ofSeconds(3)).disconnect("98765")).doesNotThrowAnyException();
        assertThat(output.getAll()).doesNotContain(ADMIN_KEY);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "401|{\"msg\":\"wrong appKey(" + ADMIN_KEY + ") format\",\"code\":-401}|DEFAULT_UNAUTHENTICATED",
        "400|{\"msg\":\"invalid(" + ADMIN_KEY + ")\",\"code\":-2}|AUTH_PROVIDER_UNAVAILABLE",
        "400|not json|AUTH_PROVIDER_UNAVAILABLE",
        "500|{\"msg\":\"internal\",\"code\":-1}|AUTH_PROVIDER_UNAVAILABLE"
    })
    void 카카오가_연결_해제를_오류로_답하면_어드민_키의_거절과_그_밖의_오류로_나눠_실패한다(
        int status,
        String body,
        ErrorCode expected,
        CapturedOutput output
    ) {
        kakao.respond(status, body);

        assertDisconnectFailsWith(expected, Duration.ofSeconds(3));
        assertThat(output.getAll()).doesNotContain(ADMIN_KEY);
    }

    @Test
    void 카카오가_연결_해제에_제한_시간_안에_답하지_않으면_카카오를_쓸_수_없다고_실패한다() {
        kakao.hang();

        assertDisconnectFailsWith(ErrorCode.AUTH_PROVIDER_UNAVAILABLE, Duration.ofMillis(300));
    }

    private void assertDisconnectFailsWith(ErrorCode expected, Duration timeout) {
        assertThatThrownBy(() -> client(timeout).disconnect("98765"))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(expected);
                assertThat(messagesOf(e)).doesNotContain(ADMIN_KEY, "98765");
            });
    }

    private void assertRejectedWith(ErrorCode expected, Duration timeout) {
        assertThatThrownBy(() -> client(timeout).verify("kakao-token-1", null))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(expected);
                assertThat(messagesOf(e)).doesNotContain("kakao-token-1");
            });
    }

    /** 전역 예외 처리기가 원인까지 로그에 남겨서, 원인의 메시지까지 이어 붙인다. */
    private static String messagesOf(Throwable e) {
        StringBuilder messages = new StringBuilder();
        for (Throwable current = e; current != null; current = current.getCause()) {
            messages.append(current.getMessage()).append('\n');
        }
        return messages.toString();
    }

    private KakaoClient client(Duration timeout) {
        return new KakaoClient(new KakaoProperties(APP_ID, ADMIN_KEY, kakao.baseUrl(), timeout));
    }

}
