package com.yakmeogeotgae.auth.dto.request;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.command.LoginCredential;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AuthLoginRequest(
    @NotNull(message = "provider는 필수입니다.")
    @Schema(description = "소셜 로그인 제공자", example = "KAKAO")
    SocialProvider provider,

    @NotBlank(message = "providerToken은 필수입니다.")
    @Schema(description = "소셜 로그인 제공자가 준 토큰. 카카오는 액세스 토큰, Apple은 ID 토큰이다", example = "카카오 액세스 토큰")
    String providerToken,

    @Schema(description = "앱이 Apple 로그인마다 새로 만든 nonce의 원래 값. Apple이면 필수다. 앱은 이 값의 SHA-256 해시를 소문자 16진수로 Apple에 보낸다. 카카오이면 보내지 않아도 되고, 보내도 쓰지 않는다", example = "nonce의 원래 값")
    String nonce
) {

    public LoginCredential toLoginCredential() {
        return LoginCredential.of(provider, providerToken, nonce);
    }

}
