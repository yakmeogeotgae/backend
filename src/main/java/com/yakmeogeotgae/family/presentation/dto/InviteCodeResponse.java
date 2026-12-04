package com.yakmeogeotgae.family.presentation.dto;

import com.yakmeogeotgae.family.domain.InviteCode;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record InviteCodeResponse(
    @Schema(description = "초대 코드. 영문 대문자와 숫자로 된 6자리", example = "A1B2C3")
    String code,

    @Schema(description = "만료 시각(KST). 이 시각부터 쓸 수 없다", example = "2026-12-05T15:20:00")
    LocalDateTime expiresAt
) {

    public static InviteCodeResponse from(InviteCode inviteCode) {
        return InviteCodeResponse.builder()
            .code(inviteCode.getCode())
            .expiresAt(inviteCode.getExpiresAt())
            .build();
    }

}
