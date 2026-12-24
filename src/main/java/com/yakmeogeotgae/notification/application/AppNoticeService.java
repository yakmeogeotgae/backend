package com.yakmeogeotgae.notification.application;

import com.yakmeogeotgae.notification.dto.result.AppNotice;
import com.yakmeogeotgae.notification.implement.AppNoticeProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AppNoticeService {

    private final AppNoticeProperties appNoticeProperties;

    public AppNotice findAppNotice() {
        return appNoticeProperties.toAppNotice();
    }

}
