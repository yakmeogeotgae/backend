package com.yakmeogeotgae.auth.application;

import com.yakmeogeotgae.auth.application.dto.NewMemberProfile;
import com.yakmeogeotgae.auth.application.dto.NewSignUpConsent;
import com.yakmeogeotgae.auth.application.dto.NewSocialAccount;
import com.yakmeogeotgae.auth.application.dto.SignUpResult;
import com.yakmeogeotgae.auth.implement.ProviderTokenVerifier;
import com.yakmeogeotgae.auth.implement.SignUpManager;
import com.yakmeogeotgae.auth.implement.SocialIdentity;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.implement.MemberManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 소셜 계정으로 가입을 마치고 서버 토큰을 발급한다. 소셜 서버를 기다리는 동안에는 트랜잭션을 열지 않는다. */
@Slf4j
@Service
@RequiredArgsConstructor
public class SignUpService {

    private final ProviderTokenVerifier providerTokenVerifier;
    private final MemberManager memberManager;
    private final SignUpManager signUpManager;

    public SignUpResult signUp(NewSignUpConsent consent, NewSocialAccount social, NewMemberProfile profile) {
        Member newMember = memberManager.newMember(
            profile.nickname(),
            profile.profileIcon(),
            consent.termsAgreed(),
            consent.privacyAgreed(),
            consent.ageConfirmed()
        );
        SocialIdentity identity = providerTokenVerifier.verify(social.provider(), social.providerToken());
        TokenResponse tokens = signUpManager.signUp(newMember, identity);

        log.info("[SignUpService] 가입 - memberId={}, provider={}", newMember.getId(), identity.provider());

        return SignUpResult.of(newMember, tokens);
    }

}
