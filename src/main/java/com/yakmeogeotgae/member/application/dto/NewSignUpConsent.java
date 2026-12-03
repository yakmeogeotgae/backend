package com.yakmeogeotgae.member.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewSignUpConsent(
    boolean termsAgreed,
    boolean privacyAgreed,
    boolean ageConfirmed
) {

    public static NewSignUpConsent of(boolean termsAgreed, boolean privacyAgreed, boolean ageConfirmed) {
        return NewSignUpConsent.builder()
            .termsAgreed(termsAgreed)
            .privacyAgreed(privacyAgreed)
            .ageConfirmed(ageConfirmed)
            .build();
    }

}
