package com.yakmeogeotgae.family.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record RenameFamily(
    Long familyId,
    String name
) {

    public static RenameFamily of(Long familyId, String name) {
        return RenameFamily.builder()
            .familyId(familyId)
            .name(name)
            .build();
    }

}
