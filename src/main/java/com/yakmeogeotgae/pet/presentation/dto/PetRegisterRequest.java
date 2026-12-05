package com.yakmeogeotgae.pet.presentation.dto;

import com.yakmeogeotgae.pet.application.dto.NewPet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.shared.web.validation.NameFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record PetRegisterRequest(
    @NotNull(message = "type은 필수입니다.")
    @Schema(description = "반려동물의 종류. DOG(강아지)나 CAT(고양이)다", example = "DOG")
    PetType type,

    @NotNull(message = "name은 필수입니다.")
    @NameFormat(subject = "반려동물 이름", max = 30)
    @Schema(description = "반려동물 이름. 한글, 영문, 숫자와 글자 사이의 띄어쓰기만 쓰고 1자 이상 30자 이하다", example = "보리")
    String name,

    @NotNull(message = "icon은 필수입니다.")
    @Schema(description = "반려동물 아이콘 코드", example = "ICON_1")
    PetIcon icon
) {

    public NewPet toNewPet(Long familyId) {
        return NewPet.of(familyId, type, name, icon);
    }

}
