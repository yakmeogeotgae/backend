package com.yakmeogeotgae.member.application;

import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.auth.implement.AppleTokenRevoker;
import com.yakmeogeotgae.auth.implement.ProviderTokenVerifier;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.dto.command.ChooseNextLeaders;
import com.yakmeogeotgae.member.dto.command.NewMemberProfile;
import com.yakmeogeotgae.member.dto.command.NewSignUpConsent;
import com.yakmeogeotgae.member.dto.command.NewSocialAccount;
import com.yakmeogeotgae.member.dto.command.RevokeAppleToken;
import com.yakmeogeotgae.member.dto.command.UpdateMemberProfile;
import com.yakmeogeotgae.member.dto.result.SignUpResult;
import com.yakmeogeotgae.member.implement.MemberManager;
import com.yakmeogeotgae.member.implement.MemberReader;
import com.yakmeogeotgae.member.implement.SignUpManager;
import com.yakmeogeotgae.member.implement.WithdrawalManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 소셜 서버를 기다리는 동안에는 트랜잭션을 열지 않는다. */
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
        Member newMember = memberManager.newMember(profile, consent);
        SocialIdentity identity = providerTokenVerifier.verify(social.provider(), social.providerToken());
        TokenResponse tokens = signUpManager.signUp(newMember, identity);

        log.info("[MemberService] 가입 - memberId={}, provider={}", newMember.getId(), identity.provider());

        return SignUpResult.of(newMember, tokens);
    }

    public Member findMember(Long memberId) {
        Member member = memberReader.find(memberId);

        return member;
    }

    public Member updateMember(Long memberId, UpdateMemberProfile profile) {
        Member member = memberManager.update(memberId, profile.nickname(), profile.profileIcon());

        return member;
    }

    /** 탈퇴를 먼저 저장하고, 트랜잭션 밖에서 Apple 토큰을 해지한다. 해지하지 못해도 탈퇴는 남는다. */
    public void withdraw(Long memberId, ChooseNextLeaders chooseNextLeaders, RevokeAppleToken revokeAppleToken) {
        SocialIdentity unlinked = withdrawalManager.withdraw(memberId, chooseNextLeaders.nextLeaderIds());

        log.info("[MemberService] 탈퇴 - memberId={}", memberId);

        appleTokenRevoker
            .revoke(memberId, unlinked, revokeAppleToken.authorizationCode(), revokeAppleToken.identityToken());
    }

}
