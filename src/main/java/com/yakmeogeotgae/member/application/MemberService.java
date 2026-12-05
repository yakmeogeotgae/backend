package com.yakmeogeotgae.member.application;

import com.yakmeogeotgae.auth.implement.AppleTokenRevoker;
import com.yakmeogeotgae.auth.implement.ProviderTokenVerifier;
import com.yakmeogeotgae.auth.implement.SocialIdentity;
import com.yakmeogeotgae.auth.implement.TokenResponse;
import com.yakmeogeotgae.member.application.dto.ChooseNextLeaders;
import com.yakmeogeotgae.member.application.dto.NewMemberProfile;
import com.yakmeogeotgae.member.application.dto.NewSignUpConsent;
import com.yakmeogeotgae.member.application.dto.NewSocialAccount;
import com.yakmeogeotgae.member.application.dto.RevokeAppleToken;
import com.yakmeogeotgae.member.application.dto.SignUpResult;
import com.yakmeogeotgae.member.application.dto.UpdateMemberProfile;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.implement.MemberManager;
import com.yakmeogeotgae.member.implement.MemberReader;
import com.yakmeogeotgae.member.implement.SignUpManager;
import com.yakmeogeotgae.member.implement.WithdrawalManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 소셜 계정으로 가입을 마치고 서버 토큰을 발급하며, 회원의 정보를 찾고 바꾸고, 탈퇴시킨다. 소셜 서버를 기다리는 동안에는 트랜잭션을 열지 않는다. */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemberService {

    private final ProviderTokenVerifier providerTokenVerifier;
    private final MemberReader memberReader;
    private final MemberManager memberManager;
    private final SignUpManager signUpManager;
    private final WithdrawalManager withdrawalManager;
    private final AppleTokenRevoker appleTokenRevoker;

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

        log.info("[MemberService] 가입 - memberId={}, provider={}", newMember.getId(), identity.provider());

        return SignUpResult.of(newMember, tokens);
    }

    public Member findMember(Long memberId) {
        return memberReader.find(memberId);
    }

    public Member updateMember(Long memberId, UpdateMemberProfile profile) {
        return memberManager.update(memberId, profile.nickname(), profile.profileIcon());
    }

    /** 탈퇴를 먼저 저장하고, 트랜잭션 밖에서 Apple 토큰을 해지한다. 해지하지 못해도 탈퇴는 남는다. */
    public void withdraw(Long memberId, ChooseNextLeaders chooseNextLeaders, RevokeAppleToken revokeAppleToken) {
        SocialIdentity unlinked = withdrawalManager.withdraw(memberId, chooseNextLeaders.nextLeaderIds());

        log.info("[MemberService] 탈퇴 - memberId={}", memberId);

        appleTokenRevoker
            .revoke(memberId, unlinked, revokeAppleToken.authorizationCode(), revokeAppleToken.identityToken());
    }

}
