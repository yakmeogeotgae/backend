package com.yakmeogeotgae.notification.dto.result;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record AppNotice(
    @Schema(description = "iOS 앱의 최소 버전. 이 버전보다 낮은 앱은 업데이트해야 쓴다. 없으면 요구하지 않는다", example = "1.0.1")
    String iosMinimumVersion,

    @Schema(description = "Android 앱의 최소 버전. 이 버전보다 낮은 앱은 업데이트해야 쓴다. 없으면 요구하지 않는다", example = "1.0.0")
    String androidMinimumVersion,

    @Schema(description = "이용약관이 바뀌는 날. 없으면 안내하지 않는다", example = "2027-03-01")
    LocalDate termsChangesOn
) {

    /** 두지 않은 값에는 {@code null}을 넘긴다. */
    public static AppNotice of(String iosMinimumVersion, String androidMinimumVersion, LocalDate termsChangesOn) {
        return AppNotice.builder()
            .iosMinimumVersion(iosMinimumVersion)
            .androidMinimumVersion(androidMinimumVersion)
            .termsChangesOn(termsChangesOn)
            .build();
    }

}
