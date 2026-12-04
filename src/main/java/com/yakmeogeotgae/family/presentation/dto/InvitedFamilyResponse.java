package com.yakmeogeotgae.family.presentation.dto;

import com.yakmeogeotgae.family.application.dto.InvitedFamily;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record InvitedFamilyResponse(
    @Schema(description = "가족 id", example = "1")
    String id,

    @Schema(description = "가족 이름", example = "우리 가족")
    String name,

    @Schema(description = "요청한 회원이 이미 이 가족의 구성원인지", example = "false")
    boolean joined
) {

    public static InvitedFamilyResponse from(InvitedFamily invitedFamily) {
        return InvitedFamilyResponse.builder()
            .id(invitedFamily.family().getId().toString())
            .name(invitedFamily.family().getName().value())
            .joined(invitedFamily.joined())
            .build();
    }

}
