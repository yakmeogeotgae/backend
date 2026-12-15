package com.yakmeogeotgae.member.implement;

import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.SocialAccountManager;
import com.yakmeogeotgae.member.domain.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class SignUpManager {

    private final MemberManager memberManager;
    private final SocialAccountManager socialAccountManager;
    private final RefreshTokenManager refreshTokenManager;

    @Transactional
    public TokenResponse signUp(Member newMember, SocialIdentity identity) {
        socialAccountManager.rejectSignedUp(identity);

        Member member = memberManager.append(newMember);
        socialAccountManager.append(member.getId(), identity);
        TokenResponse tokens = refreshTokenManager.issue(member.getId());

        return tokens;
    }

}
