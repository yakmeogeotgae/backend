package com.yakmeogeotgae.family.presentation.dto;

import com.yakmeogeotgae.family.domain.Family;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record FamilyResponse(
    @Schema(description = "가족 id", example = "1")
    String id,

    @Schema(description = "가족 이름", example = "우리 가족")
    String name,

    @Schema(description = "요청한 회원이 이 가족의 가족장인지", example = "true")
    boolean leader
) {

    public static FamilyResponse of(Family family, Long memberId) {
        return FamilyResponse.builder()
            .id(family.getId().toString())
            .name(family.getName().value())
            .leader(family.isLeader(memberId))
            .build();
    }

}
