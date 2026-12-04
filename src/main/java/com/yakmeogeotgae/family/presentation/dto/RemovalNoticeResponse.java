package com.yakmeogeotgae.family.presentation.dto;

import com.yakmeogeotgae.family.domain.Family;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record RemovalNoticeResponse(
    @Schema(description = "내보낸 가족의 id", example = "1")
    String familyId,

    @Schema(description = "내보낸 가족의 이름", example = "우리 가족")
    String familyName
) {

    public static RemovalNoticeResponse from(Family family) {
        return RemovalNoticeResponse.builder()
            .familyId(family.getId().toString())
            .familyName(family.getName().value())
            .build();
    }

}
