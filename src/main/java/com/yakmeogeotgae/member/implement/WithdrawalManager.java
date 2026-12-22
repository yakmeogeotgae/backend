package com.yakmeogeotgae.member.implement;

import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.implement.SocialAccountManager;
import com.yakmeogeotgae.auth.implement.TokenManager;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class WithdrawalManager {

    private final MemberManager memberManager;
    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final TokenManager tokenManager;
    private final SocialAccountManager socialAccountManager;

    /**
     * @param nextLeaderIds 가족 ID별 다음 가족장의 회원 ID.
     */
    @Transactional
    public SocialIdentity withdraw(Long memberId, Map<Long, Long> nextLeaderIds) {
        memberManager.withdraw(memberId);
        familyManager.leaveAll(memberId, nextLeaderIds);
        familyMemberManager.confirmAllRemovalNotices(memberId);
        tokenManager.revokeAll(memberId);

        return socialAccountManager.unlink(memberId);
    }

}
