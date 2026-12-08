package com.yakmeogeotgae.family.input;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record JoinFamily(
    Long familyId,
    String code
) {

    public static JoinFamily of(Long familyId, String code) {
        return JoinFamily.builder()
            .familyId(familyId)
            .code(code)
            .build();
    }

}
