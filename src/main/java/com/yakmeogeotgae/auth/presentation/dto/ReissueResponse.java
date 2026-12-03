package com.yakmeogeotgae.auth.presentation.dto;

import com.yakmeogeotgae.auth.implement.TokenResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record ReissueResponse(
    @Schema(description = "새 액세스 토큰. 발급한 지 1시간 뒤에 만료된다", example = "eyJhbGciOiJIUzI1NiJ9...")
    String accessToken,

    @Schema(description = "새 리프레시 토큰. 발급한 지 14일 뒤에 만료된다. 보낸 리프레시 토큰은 더 쓰지 못한다", example = "eyJhbGciOiJIUzI1NiJ9...")
    String refreshToken
) {

    public static ReissueResponse from(TokenResponse tokens) {
        return ReissueResponse.builder()
            .accessToken(tokens.accessToken())
            .refreshToken(tokens.refreshToken())
            .build();
    }

}
