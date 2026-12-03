package com.yakmeogeotgae.member.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewMemberProfile(
    String nickname,
    String profileIcon
) {

    public static NewMemberProfile of(String nickname, String profileIcon) {
        return NewMemberProfile.builder()
            .nickname(nickname)
            .profileIcon(profileIcon)
            .build();
    }

}
