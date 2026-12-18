package com.yakmeogeotgae.member.domain;

import com.yakmeogeotgae.shared.error.CustomException;

public record SignUpConsent(
    boolean termsAgreed,
    boolean privacyAgreed,
    boolean ageConfirmed
) {

    public SignUpConsent {
        validateAgreed(termsAgreed, "termsAgreed", "이용약관에 동의해야 합니다.");
        validateAgreed(privacyAgreed, "privacyAgreed", "개인정보 수집에 동의해야 합니다.");
        validateAgreed(ageConfirmed, "ageConfirmed", "만 14세 이상임을 확인해야 합니다.");
    }

    private static void validateAgreed(boolean agreed, String field, String reason) {
        if (!agreed) {
            throw CustomException.validation(field, reason);
        }
    }

}
