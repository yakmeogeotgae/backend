package com.yakmeogeotgae.notification.presentation;

import com.yakmeogeotgae.notification.application.AppNoticeService;
import com.yakmeogeotgae.notification.dto.result.AppNotice;
import com.yakmeogeotgae.shared.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/app-notice")
@RequiredArgsConstructor
class AppNoticeController extends AppNoticeControllerDocs {

    private final AppNoticeService appNoticeService;

    @Override
    @GetMapping
    public ApiResponse<AppNotice> findAppNotice() {
        AppNotice appNotice = appNoticeService.findAppNotice();

        return ApiResponse.success(appNotice);
    }

}
