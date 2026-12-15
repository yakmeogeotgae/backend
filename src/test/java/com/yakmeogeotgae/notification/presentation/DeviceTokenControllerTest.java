package com.yakmeogeotgae.notification.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static com.yakmeogeotgae.shared.BearerTokens.bearer;
import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.notification.application.DeviceTokenService;
import com.yakmeogeotgae.notification.dto.command.RegisterDeviceToken;
import com.yakmeogeotgae.notification.dto.request.DeviceTokenRegisterRequest;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.ObjectMapper;

@ControllerSliceTest(DeviceTokenController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class DeviceTokenControllerTest {

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private DeviceTokenService deviceTokenService;

    @Covers("193:AC-1")
    @Test
    void 기기_토큰을_등록하면_액세스_토큰이_나온_로그인에_등록하고_데이터_없이_성공한다() {
        var request = new DeviceTokenRegisterRequest("phone-token");

        assertThat(
            mvcTester.put()
                .uri("/v1/device-token")
                .with(bearer(tokenIssuer.issueAccessToken(7L, 12L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(deviceTokenService).registerDeviceToken(12L, RegisterDeviceToken.from("phone-token"));
    }

    @Covers("193:AC-12")
    @Test
    void 액세스_토큰_없이_등록하면_로그인이_필요하다고_거절한다() {
        var request = new DeviceTokenRegisterRequest("phone-token");

        assertThat(
            mvcTester.put()
                .uri("/v1/device-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.UNAUTHORIZED)
            .bodyJson()
            .extractingPath("$.error.code")
            .isEqualTo("DEFAULT_UNAUTHENTICATED");
        verifyNoInteractions(deviceTokenService);
    }

    @Covers("193:AC-13")
    @Test
    void 기기_토큰이_공백뿐이면_그_필드로_거절한다() {
        var request = new DeviceTokenRegisterRequest(" ");

        var result = mvcTester.put()
            .uri("/v1/device-token")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request))
            .exchange();

        assertRejectedField(result, "deviceToken", deviceTokenService);
    }

}
