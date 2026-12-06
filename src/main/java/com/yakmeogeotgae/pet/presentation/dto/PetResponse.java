package com.yakmeogeotgae.pet.presentation.dto;

import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record PetResponse(
    @Schema(description = "반려동물 id", example = "1")
    String id,

    @Schema(description = "반려동물의 종류. DOG(강아지)나 CAT(고양이)다", example = "DOG")
    PetType type,

    @Schema(description = "반려동물 이름", example = "보리")
    String name,

    @Schema(description = "반려동물 아이콘 코드", example = "ICON_1")
    PetIcon icon
) {

    public static PetResponse from(Pet pet) {
        return PetResponse.builder()
            .id(pet.getId().toString())
            .type(pet.getType())
            .name(pet.getName().value())
            .icon(pet.getIcon())
            .build();
    }

}
