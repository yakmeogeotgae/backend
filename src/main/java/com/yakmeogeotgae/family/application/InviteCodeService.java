package com.yakmeogeotgae.family.application;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.dto.command.CheckInviteCode;
import com.yakmeogeotgae.family.dto.result.InvitedFamily;
import com.yakmeogeotgae.family.implement.FamilyMemberReader;
import com.yakmeogeotgae.family.implement.InviteCodeManager;
import com.yakmeogeotgae.family.implement.InviteCodeReader;
import com.yakmeogeotgae.family.implement.InviteCodeVerifier;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class InviteCodeService {

    private final FamilyMemberReader familyMemberReader;
    private final InviteCodeReader inviteCodeReader;
    private final InviteCodeManager inviteCodeManager;
    private final InviteCodeVerifier inviteCodeVerifier;

    public InviteCode issueInviteCode(Long memberId, Long familyId) {
        InviteCode inviteCode = inviteCodeManager.issue(familyId, memberId);

        log.info("[InviteCodeService] 초대 코드 발급 - familyId={}, memberId={}", familyId, memberId);

        return inviteCode;
    }

    public Optional<InviteCode> findInviteCode(Long memberId, Long familyId) {
        return inviteCodeReader.findUsable(familyId, memberId);
    }

    public InvitedFamily findInvitedFamily(Long memberId, CheckInviteCode checkInviteCode) {
        InviteCode inviteCode = inviteCodeVerifier.verify(memberId, checkInviteCode.code());

        return familyMemberReader.findInvitedFamily(inviteCode.getFamilyId(), memberId);
    }

}
