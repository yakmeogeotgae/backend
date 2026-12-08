package com.yakmeogeotgae.family.input;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record CheckInviteCode(
    String code
) {

    public static CheckInviteCode from(String code) {
        return CheckInviteCode.builder()
            .code(code)
            .build();
    }

}
