package com.yakmeogeotgae.family.presentation.dto;

import com.yakmeogeotgae.family.application.dto.JoinFamily;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record FamilyJoinRequest(
    @NotNull(message = "code는 필수입니다.")
    @Schema(description = "참여할 가족의 초대 코드. 대문자와 소문자를 구분하지 않는다", example = "a1b2c3")
    String code
) {

    public JoinFamily toJoinFamily(Long familyId) {
        return JoinFamily.of(familyId, code);
    }

}
