package com.yakmeogeotgae.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.application.AuthService;
import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.web.AuthMember;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 토큰 확인의 판정(서명, 만료, 종류)은 {@code AccessTokenVerifierTest}가 전수로 확인한다. 여기서는 확인의 결과가 요청의 인증과 거절로 이어지는지만
 * 본다.
 */
@ControllerSliceTest(AuthController.class)
@Import({ControllerSliceSecurity.class, SecurityTest.ProbeController.class})
@RequiredArgsConstructor
class SecurityTest {

    private final MockMvcTester mvcTester;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private AuthService authService;

    @Covers("16:AC-1")
    @Test
    void 유효한_액세스_토큰으로_요청하면_컨트롤러가_그_회원의_ID를_받는다() {
        String token = tokenIssuer.issueAccessToken(7L, 11L);

        MvcTestResult result = mvcTester.get()
            .uri("/v1/probe")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .exchange();

        assertThat(result).hasStatus(HttpStatus.OK).bodyText().isEqualTo("7");
    }

    @Covers("16:AC-2")
    @Test
    void 인증이_필요한_경로에_토큰_없이_요청하면_로그인이_필요하다고_거절한다() {
        MvcTestResult result = mvcTester.get().uri("/v1/probe").exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
            .bodyJson()
            .isLenientlyEqualTo("""
                {"result": "ERROR", "error": {"status": 401, "code": "DEFAULT_UNAUTHENTICATED"}}
                """);
    }

    @Covers("16:AC-2")
    @Test
    void 서버에_없는_경로도_토큰_없이_요청하면_로그인이_필요하다고_거절한다() {
        MvcTestResult result = mvcTester.get().uri("/v1/no-such-path").exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Covers("16:AC-3")
    @ParameterizedTest
    @ValueSource(strings = {"Basic dXNlcjpwYXNz", "Bearer", "Bearer ", "bearer token"})
    void 헤더가_Bearer_형식이_아니거나_토큰이_비었으면_로그인이_필요하다고_거절한다(String header) {
        MvcTestResult result = mvcTester.get()
            .uri("/v1/probe")
            .header(HttpHeaders.AUTHORIZATION, header)
            .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
            .bodyJson()
            .isLenientlyEqualTo("""
                {"error": {"code": "DEFAULT_UNAUTHENTICATED"}}
                """);
    }

    @Covers("16:AC-4")
    @Test
    void 유효하지_않은_토큰으로_요청하면_로그인이_필요하다고_거절한다() {
        MvcTestResult result = mvcTester.get()
            .uri("/v1/probe")
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
            .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
            .bodyJson()
            .isLenientlyEqualTo("""
                {"error": {"code": "DEFAULT_UNAUTHENTICATED"}}
                """);
    }

    @RestController
    @RequestMapping("/probe")
    static class ProbeController {

        @GetMapping
        String probe(@AuthMember Long memberId) {
            return memberId.toString();
        }

    }

}
