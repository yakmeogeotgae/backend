package com.yakmeogeotgae.member.application.dto;

import com.yakmeogeotgae.member.domain.ProfileIcon;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record UpdateMemberProfile(
    String nickname,
    ProfileIcon profileIcon
) {

    public static UpdateMemberProfile of(String nickname, ProfileIcon profileIcon) {
        return UpdateMemberProfile.builder()
            .nickname(nickname)
            .profileIcon(profileIcon)
            .build();
    }

}
