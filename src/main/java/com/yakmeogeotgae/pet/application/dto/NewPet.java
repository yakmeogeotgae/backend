package com.yakmeogeotgae.pet.application.dto;

import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewPet(
    Long familyId,
    PetType type,
    String name,
    PetIcon icon
) {

    public static NewPet of(Long familyId, PetType type, String name, PetIcon icon) {
        return NewPet.builder()
            .familyId(familyId)
            .type(type)
            .name(name)
            .icon(icon)
            .build();
    }

}
