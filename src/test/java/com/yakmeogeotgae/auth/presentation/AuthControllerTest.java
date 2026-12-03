package com.yakmeogeotgae.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.yakmeogeotgae.auth.application.AuthService;
import com.yakmeogeotgae.auth.application.dto.LoginCredential;
import com.yakmeogeotgae.auth.application.dto.LogoutRefreshToken;
import com.yakmeogeotgae.auth.application.dto.ReissueRefreshToken;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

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

    @MockitoBean
    private AuthService authService;

    @Covers("21:AC-1")
    @Test
    void 로그인하면_서버_토큰_두_개가_돌아온다() {
        given(authService.login(LoginCredential.of(SocialProvider.KAKAO, "kakao-token-1")))
            .willReturn(TokenResponse.of("access-1", "refresh-1"));

        mvcTester.post()
            .uri("/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(REQUEST)
            .assertThat()
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .isEqualTo("""
                {
                  "result": "SUCCESS",
                  "data": {"accessToken": "access-1", "refreshToken": "refresh-1"},
                  "error": null
                }
                """, JsonCompareMode.STRICT);
    }

    @Covers("17:AC-1")
    @Test
    void 재발급하면_새_서버_토큰_두_개가_돌아온다() {
        given(authService.reissue(ReissueRefreshToken.from("refresh-1")))
            .willReturn(TokenResponse.of("access-2", "refresh-2"));

        mvcTester.post()
            .uri("/v1/auth/reissue")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"refreshToken": "refresh-1"}
                """)
            .assertThat()
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .isEqualTo("""
                {
                  "result": "SUCCESS",
                  "data": {"accessToken": "access-2", "refreshToken": "refresh-2"},
                  "error": null
                }
                """, JsonCompareMode.STRICT);
    }

    @Covers("17:AC-6")
    @Test
    void 로그아웃하면_보낸_리프레시_토큰으로_로그아웃하고_값_없이_성공한다() {
        mvcTester.post()
            .uri("/v1/auth/logout")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"refreshToken": "refresh-1"}
                """)
            .assertThat()
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .isEqualTo("""
                {"result": "SUCCESS", "data": null, "error": null}
                """, JsonCompareMode.STRICT);

        verify(authService).logout(LogoutRefreshToken.from("refresh-1"));
    }

    @Covers({"21:AC-6", "19:AC-9"})
    @ParameterizedTest
    @ValueSource(strings = {"\"GOOGLE\"", "\"kakao\"", "\"apple\"", "1"})
    void 지원하지_않는_제공자면_서비스를_부르지_않고_필드와_사유를_돌려준다(String provider) {
        String body = REQUEST.replace("\"KAKAO\"", provider);

        MvcTestResult result = mvcTester.post()
            .uri("/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .isLenientlyEqualTo("""
                {"error": {"code": "DEFAULT_VALIDATION_FAILED", "data": [{"field": "provider"}]}}
                """);
        assertThat(result).bodyJson().extractingPath("$.error.data[0].reason").asString().isNotBlank();
        verifyNoInteractions(authService);
    }

}
