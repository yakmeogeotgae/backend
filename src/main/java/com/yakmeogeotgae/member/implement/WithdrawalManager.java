package com.yakmeogeotgae.member.implement;

import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.SocialAccountManager;
import com.yakmeogeotgae.auth.implement.SocialIdentity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class WithdrawalManager {

    private final MemberManager memberManager;
    private final RefreshTokenManager refreshTokenManager;
    private final SocialAccountManager socialAccountManager;

    /** 회원의 탈퇴, 리프레시 토큰의 해지, 소셜 계정의 삭제를 한 트랜잭션에 저장하고, 지운 소셜 계정을 돌려준다. 하나라도 실패하면 아무것도 바뀌지 않는다. */
    @Transactional
    public SocialIdentity withdraw(Long memberId) {
        memberManager.withdraw(memberId);
        refreshTokenManager.revokeAll(memberId);

        return socialAccountManager.unlink(memberId);
    }

}
