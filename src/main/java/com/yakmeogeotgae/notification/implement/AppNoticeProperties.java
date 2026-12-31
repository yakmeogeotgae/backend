package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.notification.dto.result.AppNotice;
import java.time.LocalDate;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

@ConfigurationProperties("app-notice")
public record AppNoticeProperties(
    String iosMinimumVersion,
    String androidMinimumVersion,
    // 없으면 서버의 지역 설정에 따라 3/1/27 같은 형식도 받는다.
    @DateTimeFormat(iso = ISO.DATE)
    LocalDate termsChangesOn
) {

    public AppNoticeProperties {
        iosMinimumVersion = nullIfBlank(iosMinimumVersion);
        androidMinimumVersion = nullIfBlank(androidMinimumVersion);
    }

    public AppNotice toAppNotice() {
        return AppNotice.of(iosMinimumVersion, androidMinimumVersion, termsChangesOn);
    }

    // 두지 않은 환경 변수는 빈 문자열로 온다. 그대로 두면 응답에 빈 버전이 나간다.
    private static String nullIfBlank(String value) {
        return value == null || value.isBlank() ? null : value;
    }

}
