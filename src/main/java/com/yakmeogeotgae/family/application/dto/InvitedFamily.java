package com.yakmeogeotgae.family.application.dto;

import com.yakmeogeotgae.family.domain.Family;
import lombok.AccessLevel;
import lombok.Builder;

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
