package com.yakmeogeotgae.member.implement;

import com.yakmeogeotgae.auth.implement.RefreshTokenManager;
import com.yakmeogeotgae.auth.implement.SocialAccountManager;
import com.yakmeogeotgae.auth.implement.SocialIdentity;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.InviteCodeManager;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class WithdrawalManager {

    private final MemberManager memberManager;
    private final FamilyManager familyManager;
    private final InviteCodeManager inviteCodeManager;
    private final RefreshTokenManager refreshTokenManager;
    private final SocialAccountManager socialAccountManager;

    /**
     * 회원의 탈퇴, 가족의 정리, 삭제한 가족의 초대 코드 삭제, 리프레시 토큰의 해지, 소셜 계정의 삭제를 한 트랜잭션에 저장하고, 지운 소셜 계정을 돌려준다. 하나라도 실패하면 아무것도
     * 바뀌지 않는다.
     *
     * @param nextLeaderIds
     *            가족 ID별 다음 가족장의 회원 ID.
     */
    @Transactional
    public SocialIdentity withdraw(Long memberId, Map<Long, Long> nextLeaderIds) {
        memberManager.withdraw(memberId);
        familyManager.leaveAll(memberId, nextLeaderIds)
            .forEach(inviteCodeManager::delete);
        refreshTokenManager.revokeAll(memberId);

        return socialAccountManager.unlink(memberId);
    }

}
