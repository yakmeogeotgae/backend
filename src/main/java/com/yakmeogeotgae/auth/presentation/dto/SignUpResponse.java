package com.yakmeogeotgae.auth.presentation.dto;

import com.yakmeogeotgae.auth.application.dto.SignUpResult;
import com.yakmeogeotgae.member.domain.Member;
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

    @Builder(access = AccessLevel.PRIVATE)
    public record MemberResponse(
        @Schema(description = "회원 id", example = "1")
        String id,

        @Schema(description = "닉네임", example = "콩이 누나")
        String nickname,

        @Schema(description = "프로필 아이콘 코드", example = "ICON_1")
        String profileIcon
    ) {

        public static MemberResponse from(Member member) {
            return MemberResponse.builder()
                .id(member.getId().toString())
                .nickname(member.getNickname().value())
                .profileIcon(member.getProfileIcon().name())
                .build();
        }

    }

}
