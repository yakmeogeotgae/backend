package com.yakmeogeotgae.auth.presentation.dto;

import com.yakmeogeotgae.auth.application.dto.LoginCredential;
import com.yakmeogeotgae.auth.domain.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AuthLoginRequest(
    @NotNull(message = "provider는 필수입니다.")
    @Schema(description = "소셜 로그인 제공자", example = "KAKAO")
    SocialProvider provider,

    @NotBlank(message = "providerToken은 필수입니다.")
    @Schema(description = "소셜 로그인 제공자가 준 토큰. 카카오는 액세스 토큰, Apple은 ID 토큰이다", example = "카카오 액세스 토큰")
    String providerToken
) {

    public LoginCredential toLoginCredential() {
        return LoginCredential.of(provider, providerToken);
    }

}
