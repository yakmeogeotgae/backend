package com.yakmeogeotgae.family.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewFamily(
    String name
) {

    public static NewFamily from(String name) {
        return NewFamily.builder()
            .name(name)
            .build();
    }

}
