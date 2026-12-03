package com.yakmeogeotgae.member.application.dto;

import com.yakmeogeotgae.member.domain.ProfileIcon;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewMemberProfile(
    String nickname,
    ProfileIcon profileIcon
) {

    public static NewMemberProfile of(String nickname, ProfileIcon profileIcon) {
        return NewMemberProfile.builder()
            .nickname(nickname)
            .profileIcon(profileIcon)
            .build();
    }

}
