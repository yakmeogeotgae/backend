package com.yakmeogeotgae.family.presentation.dto;

import com.yakmeogeotgae.family.application.dto.CheckInviteCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record InviteCodeCheckRequest(
    @NotNull(message = "code는 필수입니다.")
    @Schema(description = "입력한 초대 코드. 대문자와 소문자를 구분하지 않는다", example = "a1b2c3")
    String code
) {

    public CheckInviteCode toCheckInviteCode() {
        return CheckInviteCode.from(code);
    }

}
