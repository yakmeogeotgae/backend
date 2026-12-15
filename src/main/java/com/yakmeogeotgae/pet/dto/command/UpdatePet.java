package com.yakmeogeotgae.pet.dto.command;

import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record UpdatePet(
    Long petId,
    PetType type,
    String name,
    PetIcon icon
) {

    public static UpdatePet of(Long petId, PetType type, String name, PetIcon icon) {
        return UpdatePet.builder()
            .petId(petId)
            .type(type)
            .name(name)
            .icon(icon)
            .build();
    }

}
