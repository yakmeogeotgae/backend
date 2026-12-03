package com.yakmeogeotgae.auth.presentation.dto;

import com.yakmeogeotgae.auth.application.dto.LoginCredential;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AuthLoginRequest(
    @NotNull(message = "provider는 필수입니다.")
    @Pattern(regexp = "KAKAO", message = "지원하는 소셜 로그인은 KAKAO뿐입니다.")
    @Schema(description = "소셜 로그인 제공자", example = "KAKAO")
    String provider,

    @NotBlank(message = "providerToken은 필수입니다.")
    @Schema(description = "소셜 로그인 제공자가 준 액세스 토큰", example = "카카오 액세스 토큰")
    String providerToken
) {

    public LoginCredential toLoginCredential() {
        return LoginCredential.of(provider, providerToken);
    }

}
