package com.yakmeogeotgae.member.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record UpdateMemberProfile(
    String nickname,
    String profileIcon
) {

    public static UpdateMemberProfile of(String nickname, String profileIcon) {
        return UpdateMemberProfile.builder()
            .nickname(nickname)
            .profileIcon(profileIcon)
            .build();
    }

}
