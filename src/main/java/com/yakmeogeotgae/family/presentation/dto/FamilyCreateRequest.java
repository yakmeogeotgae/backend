package com.yakmeogeotgae.family.presentation.dto;

import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.shared.web.validation.NameFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record FamilyCreateRequest(
    @NotNull(message = "name은 필수입니다.")
    @NameFormat(subject = "가족 이름", max = 30)
    @Schema(description = "가족 이름. 한글, 영문, 숫자와 글자 사이의 띄어쓰기만 쓰고 1자 이상 30자 이하다", example = "우리 가족")
    String name
) {

    public NewFamily toNewFamily() {
        return NewFamily.from(name);
    }

}
