package com.yakmeogeotgae.member.implement;

import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.dto.result.TokenResponse;
import com.yakmeogeotgae.auth.implement.SocialAccountManager;
import com.yakmeogeotgae.auth.implement.SocialAccountValidator;
import com.yakmeogeotgae.auth.implement.TokenManager;
import com.yakmeogeotgae.member.domain.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class SignUpManager {

    private final MemberManager memberManager;
    private final SocialAccountValidator socialAccountValidator;
    private final SocialAccountManager socialAccountManager;
    private final TokenManager tokenManager;

    @Transactional
    public TokenResponse signUp(Member newMember, SocialIdentity identity) {
        socialAccountValidator.validateNotSignedUp(identity);

        Member member = memberManager.append(newMember);
        socialAccountManager.append(member.getId(), identity);

        return tokenManager.issue(member.getId());
    }

}
