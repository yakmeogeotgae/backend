package com.yakmeogeotgae.auth.presentation.dto;

import com.yakmeogeotgae.auth.application.dto.LogoutRefreshToken;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record AuthLogoutRequest(
    @NotBlank(message = "refreshToken은 필수입니다.")
    @Schema(description = "로그아웃할 기기의 리프레시 토큰", example = "eyJhbGciOiJIUzI1NiJ9...")
    String refreshToken
) {

    public LogoutRefreshToken toLogoutRefreshToken() {
        return LogoutRefreshToken.from(refreshToken);
    }

}
