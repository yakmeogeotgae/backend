package com.yakmeogeotgae.member.presentation.dto;

import com.yakmeogeotgae.member.application.dto.SignUpResult;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record SignUpResponse(
    @Schema(description = "서버의 액세스 토큰. 발급한 지 1시간 뒤에 만료된다", example = "eyJhbGciOiJIUzI1NiJ9...")
    String accessToken,

    @Schema(description = "서버의 리프레시 토큰. 발급한 지 14일 뒤에 만료된다", example = "eyJhbGciOiJIUzI1NiJ9...")
    String refreshToken,

    @Schema(description = "가입한 회원")
    MemberResponse member
) {

    public static SignUpResponse from(SignUpResult result) {
        return SignUpResponse.builder()
            .accessToken(result.tokens().accessToken())
            .refreshToken(result.tokens().refreshToken())
            .member(MemberResponse.from(result.member()))
            .build();
    }

}
