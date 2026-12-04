package com.yakmeogeotgae.family.presentation.dto;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.member.domain.Member;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record FamilyMemberResponse(
    @Schema(description = "회원 id", example = "1")
    String id,

    @Schema(description = "닉네임", example = "콩이 누나")
    String nickname,

    @Schema(description = "프로필 아이콘 코드", example = "ICON_1")
    String profileIcon,

    @Schema(description = "이 구성원이 가족장인지", example = "true")
    boolean leader
) {

    public static FamilyMemberResponse of(Member member, Family family) {
        return FamilyMemberResponse.builder()
            .id(member.getId().toString())
            .nickname(member.getNickname().value())
            .profileIcon(member.getProfileIcon().name())
            .leader(family.isLeader(member.getId()))
            .build();
    }

}
