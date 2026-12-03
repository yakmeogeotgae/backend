package com.yakmeogeotgae.member.presentation.dto;

import com.yakmeogeotgae.member.application.dto.NewMemberProfile;
import com.yakmeogeotgae.member.application.dto.NewSignUpConsent;
import com.yakmeogeotgae.member.application.dto.NewSocialAccount;
import com.yakmeogeotgae.member.presentation.validation.NicknameFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 값의 규칙은 도메인이 지키고, 이 DTO는 같은 규칙을 요청 단계에서 미리 확인한다(`docs/conventions.md`의 "검증"). */
public record MemberSignUpRequest(
    @NotNull(message = "provider는 필수입니다.")
    @Pattern(regexp = "KAKAO", message = "지원하는 소셜 로그인은 KAKAO뿐입니다.")
    @Schema(description = "소셜 로그인 제공자", example = "KAKAO")
    String provider,

    @NotBlank(message = "providerToken은 필수입니다.")
    @Schema(description = "소셜 로그인 제공자가 준 액세스 토큰", example = "카카오 액세스 토큰")
    String providerToken,

    @NotNull(message = "nickname은 필수입니다.")
    @NicknameFormat
    @Schema(description = "닉네임. 한글, 영문, 숫자와 글자 사이의 띄어쓰기만 쓰고 1자 이상 30자 이하다", example = "콩이 누나")
    String nickname,

    @NotNull(message = "profileIcon은 필수입니다.")
    @Pattern(regexp = "ICON_[1-3]", message = "준비된 아이콘 중에서 골라야 합니다.")
    @Schema(description = "프로필 아이콘 코드", example = "ICON_1")
    String profileIcon,

    @NotNull(message = "termsAgreed는 필수입니다.")
    @AssertTrue(message = "이용약관에 동의해야 합니다.")
    @Schema(description = "이용약관 동의", example = "true")
    Boolean termsAgreed,

    @NotNull(message = "privacyAgreed는 필수입니다.")
    @AssertTrue(message = "개인정보 수집에 동의해야 합니다.")
    @Schema(description = "개인정보 수집 동의", example = "true")
    Boolean privacyAgreed,

    @NotNull(message = "ageConfirmed는 필수입니다.")
    @AssertTrue(message = "만 14세 이상임을 확인해야 합니다.")
    @Schema(description = "만 14세 이상 확인", example = "true")
    Boolean ageConfirmed
) {

    public NewSignUpConsent toNewSignUpConsent() {
        return NewSignUpConsent.of(termsAgreed, privacyAgreed, ageConfirmed);
    }

    public NewSocialAccount toNewSocialAccount() {
        return NewSocialAccount.of(provider, providerToken);
    }

    public NewMemberProfile toNewMemberProfile() {
        return NewMemberProfile.of(nickname, profileIcon);
    }

}
