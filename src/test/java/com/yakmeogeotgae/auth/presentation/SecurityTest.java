package com.yakmeogeotgae.auth.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static com.yakmeogeotgae.shared.BearerTokens.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.application.AuthService;
import com.yakmeogeotgae.auth.implement.JwtProperties;
import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.auth.presentation.dto.AuthLogoutRequest;
import com.yakmeogeotgae.auth.presentation.dto.AuthReissueRequest;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.web.AuthMember;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

/**
 * 토큰 확인의 판정(서명, 만료, 종류)은 {@code TokenVerifierTest}가 전수로 확인한다. 여기서는 확인의 결과가 요청의 인증과 거절로 이어지는지만
 * 본다.
 */
@ControllerSliceTest(AuthController.class)
@Import({ControllerSliceSecurity.class, SecurityTest.ProbeController.class})
@RequiredArgsConstructor
class SecurityTest {

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;
    private final TokenIssuer tokenIssuer;
    private final JwtProperties jwtProperties;

    @MockitoBean
    private AuthService authService;

    @Covers("16:AC-1")
    @Test
    void 유효한_액세스_토큰으로_요청하면_컨트롤러가_그_회원의_ID를_받는다() {
        assertThat(
            mvcTester.get()
                .uri("/v1/probe")
                .with(accessTokenOf(tokenIssuer, 7L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyText()
            .isEqualTo("7");
    }

    @Covers("16:AC-2")
    @Test
    void 인증이_필요한_경로에_토큰_없이_요청하면_로그인이_필요하다고_거절한다() {
        assertThat(
            mvcTester.get()
                .uri("/v1/probe")
        )
            .apply(print())
            .hasStatus(HttpStatus.UNAUTHORIZED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("ERROR"))
            .hasPathSatisfying("$.error.status", v -> v.assertThat().isEqualTo(401))
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_UNAUTHENTICATED"));
    }

    @Covers("16:AC-2")
    @Test
    void 서버에_없는_경로도_토큰_없이_요청하면_로그인이_필요하다고_거절한다() {
        assertThat(
            mvcTester.get()
                .uri("/v1/no-such-path")
        )
            .apply(print())
            .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Covers("16:AC-3")
    @ParameterizedTest
    @ValueSource(strings = {"Basic dXNlcjpwYXNz", "Bearer", "Bearer ", "bearer token"})
    void 헤더가_Bearer_형식이_아니거나_토큰이_비었으면_로그인이_필요하다고_거절한다(String header) {
        assertThat(
            mvcTester.get()
                .uri("/v1/probe")
                .header(HttpHeaders.AUTHORIZATION, header)
        )
            .apply(print())
            .hasStatus(HttpStatus.UNAUTHORIZED)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_UNAUTHENTICATED"));
    }

    @Covers("16:AC-4")
    @Test
    void 유효하지_않은_토큰으로_요청하면_로그인이_필요하다고_거절한다() {
        assertThat(
            mvcTester.get()
                .uri("/v1/probe")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
        )
            .apply(print())
            .hasStatus(HttpStatus.UNAUTHORIZED)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_UNAUTHENTICATED"));
    }

    @Covers("17:AC-2")
    @Test
    void 재발급은_액세스_토큰_없이_요청해도_처리한다() {
        given(authService.reissue(any())).willReturn(TokenResponse.of("access-2", "refresh-2"));

        var request = new AuthReissueRequest("refresh-1");

        assertThat(
            mvcTester.post()
                .uri("/v1/auth/reissue")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK);
    }

    @Covers("17:AC-2")
    @Test
    void 재발급은_유효하지_않은_액세스_토큰이_붙어_있어도_처리한다() {
        given(authService.reissue(any())).willReturn(TokenResponse.of("access-2", "refresh-2"));

        var request = new AuthReissueRequest("refresh-1");

        assertThat(
            mvcTester.post()
                .uri("/v1/auth/reissue")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK);
    }

    @Covers("17:AC-10")
    @Test
    void 로그아웃은_액세스_토큰_없이_요청해도_처리한다() {
        var request = new AuthLogoutRequest("refresh-1");

        assertThat(
            mvcTester.post()
                .uri("/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK);
    }

    @Covers("17:AC-10")
    @Test
    void 로그아웃은_유효하지_않은_액세스_토큰이_붙어_있어도_처리한다() {
        var request = new AuthLogoutRequest("refresh-1");

        assertThat(
            mvcTester.post()
                .uri("/v1/auth/logout")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK);
    }

    @Covers("17:AC-2")
    @Test
    void 재발급은_만료된_액세스_토큰이_붙어_있어도_처리한다() {
        given(authService.reissue(any())).willReturn(TokenResponse.of("access-2", "refresh-2"));

        var request = new AuthReissueRequest("refresh-1");

        assertThat(
            mvcTester.post()
                .uri("/v1/auth/reissue")
                .with(expiredAccessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK);
    }

    @Covers("17:AC-10")
    @Test
    void 로그아웃은_만료된_액세스_토큰이_붙어_있어도_처리한다() {
        var request = new AuthLogoutRequest("refresh-1");

        assertThat(
            mvcTester.post()
                .uri("/v1/auth/logout")
                .with(expiredAccessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK);
    }

    private RequestPostProcessor expiredAccessToken() {
        var twoHoursAgo = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneId.of("Asia/Seoul"));

        return bearer(new TokenIssuer(jwtProperties, twoHoursAgo).issueAccessToken(7L, 11L));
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
