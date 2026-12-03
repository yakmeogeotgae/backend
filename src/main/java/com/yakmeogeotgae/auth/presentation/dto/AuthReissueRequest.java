package com.yakmeogeotgae.auth.presentation.dto;

import com.yakmeogeotgae.auth.application.dto.ReissueRefreshToken;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record AuthReissueRequest(
    @NotBlank(message = "refreshToken은 필수입니다.")
    @Schema(description = "서버가 준 리프레시 토큰", example = "eyJhbGciOiJIUzI1NiJ9...")
    String refreshToken
) {

    public ReissueRefreshToken toReissueRefreshToken() {
        return ReissueRefreshToken.from(refreshToken);
    }

}
