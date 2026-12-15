package com.yakmeogeotgae.auth.presentation;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.application.AuthService;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.command.LoginCredential;
import com.yakmeogeotgae.auth.dto.command.LogoutRefreshToken;
import com.yakmeogeotgae.auth.dto.command.ReissueRefreshToken;
import com.yakmeogeotgae.auth.dto.request.AuthLoginRequest;
import com.yakmeogeotgae.auth.dto.request.AuthLogoutRequest;
import com.yakmeogeotgae.auth.dto.request.AuthReissueRequest;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

@ControllerSliceTest(AuthController.class)
@RequiredArgsConstructor
class AuthControllerTest {

    private static final String REQUEST = """
        {
          "provider": "KAKAO",
          "providerToken": "kakao-token-1"
        }
        """;

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @Covers("21:AC-1")
    @Test
    void 로그인하면_서버_토큰_두_개가_돌아온다() {
        given(authService.login(LoginCredential.of(SocialProvider.KAKAO, "kakao-token-1")))
            .willReturn(TokenResponse.of("access-1", "refresh-1"));

        var request = new AuthLoginRequest(SocialProvider.KAKAO, "kakao-token-1");

        assertThat(
            mvcTester.post()
                .uri("/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.accessToken", v -> v.assertThat().isEqualTo("access-1"))
            .hasPathSatisfying("$.data.refreshToken", v -> v.assertThat().isEqualTo("refresh-1"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("17:AC-1")
    @Test
    void 재발급하면_새_서버_토큰_두_개가_돌아온다() {
        given(authService.reissue(ReissueRefreshToken.from("refresh-1")))
            .willReturn(TokenResponse.of("access-2", "refresh-2"));

        var request = new AuthReissueRequest("refresh-1");

        assertThat(
            mvcTester.post()
                .uri("/v1/auth/reissue")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.accessToken", v -> v.assertThat().isEqualTo("access-2"))
            .hasPathSatisfying("$.data.refreshToken", v -> v.assertThat().isEqualTo("refresh-2"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("17:AC-6")
    @Test
    void 로그아웃하면_보낸_리프레시_토큰으로_로그아웃하고_값_없이_성공한다() {
        var request = new AuthLogoutRequest("refresh-1");

        assertThat(
            mvcTester.post()
                .uri("/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());

        verify(authService).logout(LogoutRefreshToken.from("refresh-1"));
    }

    @Covers({"21:AC-6", "19:AC-9"})
    @Test
    void 지원하지_않는_제공자면_서비스를_부르지_않고_필드와_사유를_돌려준다() {
        String body = REQUEST.replace("\"KAKAO\"", "\"GOOGLE\"");

        MvcTestResult result = mvcTester.post()
            .uri("/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();

        assertRejectedField(result, "provider", authService);
    }

}
