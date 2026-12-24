package com.yakmeogeotgae.notification.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.notification.application.AppNoticeService;
import com.yakmeogeotgae.notification.dto.result.AppNotice;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@ControllerSliceTest(AppNoticeController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class AppNoticeControllerTest {

    private final MockMvcTester mvcTester;

    @MockitoBean
    private AppNoticeService appNoticeService;

    @Test
    void 액세스_토큰_없이_조회하면_두_플랫폼의_최소_버전과_약관이_바뀌는_날을_돌려준다() {
        given(appNoticeService.findAppNotice()).willReturn(AppNotice.of("1.0.1", "1.0.0", LocalDate.of(2027, 3, 1)));

        assertThat(
            mvcTester.get()
                .uri("/api/v1/app-notice")
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.data.iosMinimumVersion", v -> v.assertThat().isEqualTo("1.0.1"))
            .hasPathSatisfying("$.data.androidMinimumVersion", v -> v.assertThat().isEqualTo("1.0.0"))
            .hasPathSatisfying("$.data.termsChangesOn", v -> v.assertThat().isEqualTo("2027-03-01"));
    }

    @Test
    void 조회는_유효하지_않은_액세스_토큰이_붙어_있어도_처리한다() {
        given(appNoticeService.findAppNotice()).willReturn(AppNotice.of("1.0.1", "1.0.0", LocalDate.of(2027, 3, 1)));

        assertThat(
            mvcTester.get()
                .uri("/api/v1/app-notice")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.data.iosMinimumVersion", v -> v.assertThat().isEqualTo("1.0.1"));
    }

}
