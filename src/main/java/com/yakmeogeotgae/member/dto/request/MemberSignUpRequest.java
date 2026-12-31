package com.yakmeogeotgae.member.dto.request;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.dto.command.NewMemberProfile;
import com.yakmeogeotgae.member.dto.command.NewSignUpConsent;
import com.yakmeogeotgae.member.dto.command.NewSocialAccount;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MemberSignUpRequest(
    @NotNull(message = "provider는 필수입니다.")
    @Schema(description = "소셜 로그인 제공자", example = "KAKAO")
    SocialProvider provider,

    @NotBlank(message = "providerToken은 필수입니다.")
    @Schema(description = "소셜 로그인 제공자가 준 토큰. 카카오는 액세스 토큰, Apple은 ID 토큰이다", example = "카카오 액세스 토큰")
    String providerToken,

    @Schema(description = "앱이 Apple 로그인마다 새로 만든 nonce의 원래 값. Apple이면 필수다. 앱은 이 값의 SHA-256 해시를 소문자 16진수로 Apple에 보낸다. 카카오이면 보내지 않아도 되고, 보내도 쓰지 않는다", example = "nonce의 원래 값")
    String nonce,

    @NotNull(message = "nickname은 필수입니다.")
    @Schema(description = "닉네임. 한글, 영문, 숫자와 글자 사이의 띄어쓰기만 쓰고 1자 이상 30자 이하다", example = "콩이 누나")
    String nickname,

    @NotNull(message = "profileIcon은 필수입니다.")
    @Schema(description = "프로필 아이콘 코드", example = "ICON_1")
    ProfileIcon profileIcon,

    @NotNull(message = "termsAgreed는 필수입니다.")
    @Schema(description = "이용약관 동의", example = "true")
    Boolean termsAgreed,

    @NotNull(message = "privacyAgreed는 필수입니다.")
    @Schema(description = "개인정보 수집 동의", example = "true")
    Boolean privacyAgreed,

    @NotNull(message = "ageConfirmed는 필수입니다.")
    @Schema(description = "만 14세 이상 확인", example = "true")
    Boolean ageConfirmed
) {

    public NewSignUpConsent toNewSignUpConsent() {
        return NewSignUpConsent.of(termsAgreed, privacyAgreed, ageConfirmed);
    }

    public NewSocialAccount toNewSocialAccount() {
        return NewSocialAccount.of(provider, providerToken, nonce);
    }

    public NewMemberProfile toNewMemberProfile() {
        return NewMemberProfile.of(nickname, profileIcon);
    }

}
