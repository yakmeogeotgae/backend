package com.yakmeogeotgae.pet.dto.command;

import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewPet(
    PetType type,
    String name,
    PetIcon icon
) {

    public static NewPet of(PetType type, String name, PetIcon icon) {
        return NewPet.builder()
            .type(type)
            .name(name)
            .icon(icon)
            .build();
    }

}
