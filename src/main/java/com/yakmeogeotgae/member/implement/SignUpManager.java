package com.yakmeogeotgae.member.implement;

import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.SocialAccountManager;
import com.yakmeogeotgae.auth.implement.SocialIdentity;
import com.yakmeogeotgae.auth.implement.TokenResponse;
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

    /** 회원, 소셜 계정, 리프레시 토큰을 한 트랜잭션에 저장한다. 하나라도 실패하면 아무것도 남지 않는다. */
    @Transactional
    public TokenResponse signUp(Member newMember, SocialIdentity identity) {
        socialAccountManager.rejectSignedUp(identity);

        Member member = memberManager.append(newMember);
        socialAccountManager.append(member.getId(), identity);

        return refreshTokenManager.issue(member.getId());
    }

}
