package com.yakmeogeotgae.family.application.dto;

import com.yakmeogeotgae.family.domain.Family;
import lombok.AccessLevel;
import lombok.Builder;

/** 입력한 초대 코드의 가족과, 코드를 입력한 회원이 이미 그 가족의 구성원인지. */
@Builder(access = AccessLevel.PRIVATE)
public record InvitedFamily(
    Family family,
    boolean joined
) {

    public static InvitedFamily of(Family family, boolean joined) {
        return InvitedFamily.builder()
            .family(family)
            .joined(joined)
            .build();
    }

}
