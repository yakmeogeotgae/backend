package com.yakmeogeotgae.family.application;

import com.yakmeogeotgae.family.application.dto.CheckInviteCode;
import com.yakmeogeotgae.family.application.dto.FamilyWithMembers;
import com.yakmeogeotgae.family.application.dto.InvitedFamily;
import com.yakmeogeotgae.family.application.dto.JoinFamily;
import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.family.implement.InviteCodeManager;
import com.yakmeogeotgae.family.implement.InviteCodeReader;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.implement.MemberReader;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class FamilyService {

    private final FamilyReader familyReader;
    private final FamilyManager familyManager;
    private final MemberReader memberReader;
    private final InviteCodeReader inviteCodeReader;
    private final InviteCodeManager inviteCodeManager;

    public Family createFamily(Long memberId, NewFamily newFamily) {
        Family family = familyManager.create(memberId, newFamily.name());

        log.info("[FamilyService] 가족 만들기 - familyId={}, memberId={}", family.getId(), memberId);

        return family;
    }

    public List<Family> findFamilies(Long memberId) {
        return familyReader.findJoinedBy(memberId);
    }

    public FamilyWithMembers findMembers(Long memberId, Long familyId) {
        Family family = familyReader.findAsMember(familyId, memberId);
        List<Long> memberIds = familyReader.findMemberIds(familyId);
        List<Member> members = memberReader.findAll(memberIds);

        return FamilyWithMembers.of(family, members);
    }

    public InviteCode issueInviteCode(Long memberId, Long familyId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        InviteCode inviteCode = inviteCodeManager.issue(family.getId());

        log.info("[FamilyService] 초대 코드 발급 - familyId={}, memberId={}", family.getId(), memberId);

        return inviteCode;
    }

    /** 쓸 수 있는 초대 코드는 많아야 하나다(R-FAMILY-4). */
    public List<InviteCode> findInviteCodes(Long memberId, Long familyId) {
        Family family = familyReader.findForLeader(familyId, memberId);

        return inviteCodeReader.findUsable(family.getId())
            .stream()
            .toList();
    }

    /** 코드를 확인한 것만으로는 참여하지 않는다. */
    public InvitedFamily findInvitedFamily(Long memberId, CheckInviteCode checkInviteCode) {
        InviteCode inviteCode = inviteCodeReader.findUsableByCode(checkInviteCode.code());
        Family family = familyReader.find(inviteCode.getFamilyId());
        boolean joined = familyReader.existsMember(family.getId(), memberId);

        return InvitedFamily.of(family, joined);
    }

    public Family joinFamily(Long memberId, JoinFamily joinFamily) {
        InviteCode inviteCode = inviteCodeReader.findForJoin(joinFamily.familyId(), joinFamily.code());
        Family family = familyReader.find(inviteCode.getFamilyId());

        familyManager.join(family.getId(), memberId);

        log.info("[FamilyService] 가족 참여 - familyId={}, memberId={}", family.getId(), memberId);

        return family;
    }

}
