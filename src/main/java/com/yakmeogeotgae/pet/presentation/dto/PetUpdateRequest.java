package com.yakmeogeotgae.pet.presentation.dto;

import com.yakmeogeotgae.pet.application.dto.UpdatePet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.shared.web.validation.NameFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record PetUpdateRequest(
    @NotNull(message = "type은 필수입니다.")
    @Schema(description = "새 종류. DOG(강아지)나 CAT(고양이)다. 바꾸지 않으면 지금의 값을 보낸다", example = "CAT")
    PetType type,

    @NotNull(message = "name은 필수입니다.")
    @NameFormat(subject = "반려동물 이름", max = 30)
    @Schema(description = "새 반려동물 이름. 한글, 영문, 숫자와 글자 사이의 띄어쓰기만 쓰고 1자 이상 30자 이하다. 바꾸지 않으면 지금의 값을 보낸다", example = "보리")
    String name,

    @NotNull(message = "icon은 필수입니다.")
    @Schema(description = "새 반려동물 아이콘 코드. 바꾸지 않으면 지금의 값을 보낸다", example = "ICON_2")
    PetIcon icon
) {

    public UpdatePet toUpdatePet(Long familyId, Long petId) {
        return UpdatePet.of(familyId, petId, type, name, icon);
    }

}
