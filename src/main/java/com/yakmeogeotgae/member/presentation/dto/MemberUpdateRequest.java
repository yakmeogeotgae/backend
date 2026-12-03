package com.yakmeogeotgae.member.presentation.dto;

import com.yakmeogeotgae.member.application.dto.UpdateMemberProfile;
import com.yakmeogeotgae.member.presentation.validation.NicknameFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 바꾸지 않는 값도 함께 두 값을 모두 받는다. */
public record MemberUpdateRequest(
    @NotNull(message = "nickname은 필수입니다.")
    @NicknameFormat
    @Schema(description = "닉네임. 한글, 영문, 숫자와 글자 사이의 띄어쓰기만 쓰고 1자 이상 30자 이하다", example = "콩이 누나")
    String nickname,

    @NotNull(message = "profileIcon은 필수입니다.")
    @Pattern(regexp = "ICON_[1-3]", message = "준비된 아이콘 중에서 골라야 합니다.")
    @Schema(description = "프로필 아이콘 코드", example = "ICON_2")
    String profileIcon
) {

    public UpdateMemberProfile toUpdateMemberProfile() {
        return UpdateMemberProfile.of(nickname, profileIcon);
    }

}
