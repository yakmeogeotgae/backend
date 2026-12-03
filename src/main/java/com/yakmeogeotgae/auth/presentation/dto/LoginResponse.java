package com.yakmeogeotgae.auth.presentation.dto;

import com.yakmeogeotgae.auth.implement.TokenResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record LoginResponse(
    @Schema(description = "서버의 액세스 토큰. 발급한 지 1시간 뒤에 만료된다", example = "eyJhbGciOiJIUzI1NiJ9...")
    String accessToken,

    @Schema(description = "서버의 리프레시 토큰. 발급한 지 14일 뒤에 만료된다", example = "eyJhbGciOiJIUzI1NiJ9...")
    String refreshToken
) {

    public static LoginResponse from(TokenResponse tokens) {
        return LoginResponse.builder()
            .accessToken(tokens.accessToken())
            .refreshToken(tokens.refreshToken())
            .build();
    }

}
