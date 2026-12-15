package com.yakmeogeotgae.notification.presentation;

import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.notification.application.DeviceTokenService;
import com.yakmeogeotgae.notification.dto.command.RegisterDeviceToken;
import com.yakmeogeotgae.notification.dto.request.DeviceTokenRegisterRequest;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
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

    @MockitoBean
    private DeviceTokenService deviceTokenService;

    @Covers({"193:AC-1", "193:AC-14"})
    @Test
    void 액세스_토큰_없이_리프레시_토큰과_기기_토큰을_보내면_등록하고_데이터_없이_성공한다() {
        var request = new DeviceTokenRegisterRequest("refresh-1", "phone-token");

        assertThat(
            mvcTester.put()
                .uri("/v1/device-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(deviceTokenService).registerDeviceToken(RegisterDeviceToken.of("refresh-1", "phone-token"));
    }

    @Covers("193:AC-14")
    @Test
    void 등록은_유효하지_않은_액세스_토큰이_붙어_있어도_처리한다() {
        var request = new DeviceTokenRegisterRequest("refresh-1", "phone-token");

        assertThat(
            mvcTester.put()
                .uri("/v1/device-token")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK);
    }

    @Covers("193:AC-13")
    @ParameterizedTest
    @CsvSource({"' ', phone-token, refreshToken", "refresh-1, ' ', deviceToken"})
    void 리프레시_토큰이나_기기_토큰이_공백뿐이면_그_필드로_거절한다(String refreshToken, String deviceToken, String field) {
        var request = new DeviceTokenRegisterRequest(refreshToken, deviceToken);

        var result = mvcTester.put()
            .uri("/v1/device-token")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request))
            .exchange();

        assertRejectedField(result, field, deviceTokenService);
    }

}
