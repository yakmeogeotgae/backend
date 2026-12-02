package com.yakmeogeotgae.member.domain;

import com.yakmeogeotgae.shared.error.CustomException;

/** 가입에 필요한 약관·개인정보 동의와 나이 확인(MEM-13). 모두 마친 동의만 만들어지고, 저장하지 않는다. */
public record SignUpConsent(
    boolean termsAgreed,
    boolean privacyAgreed,
    boolean ageConfirmed
) {

    public SignUpConsent {
        require(termsAgreed, "termsAgreed", "이용약관에 동의해야 합니다.");
        require(privacyAgreed, "privacyAgreed", "개인정보 수집에 동의해야 합니다.");
        require(ageConfirmed, "ageConfirmed", "만 14세 이상임을 확인해야 합니다.");
    }

    private static void require(boolean agreed, String field, String reason) {
        if (!agreed) {
            throw CustomException.validation(field, reason);
        }
    }

}
