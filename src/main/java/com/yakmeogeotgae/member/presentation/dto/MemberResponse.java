package com.yakmeogeotgae.member.presentation.dto;

import com.yakmeogeotgae.member.domain.Member;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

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
