package com.yakmeogeotgae.family.application;

import com.yakmeogeotgae.family.application.dto.CheckInviteCode;
import com.yakmeogeotgae.family.application.dto.FamilyWithMembers;
import com.yakmeogeotgae.family.application.dto.InvitedFamily;
import com.yakmeogeotgae.family.application.dto.JoinFamily;
import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.application.dto.RenameFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.family.implement.InviteCodeManager;
import com.yakmeogeotgae.family.implement.InviteCodeReader;
import com.yakmeogeotgae.family.implement.InviteCodeVerifier;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.implement.MemberReader;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class FamilyService {

    private final FamilyReader familyReader;
    private final FamilyManager familyManager;
    private final MemberReader memberReader;
    private final InviteCodeReader inviteCodeReader;
    private final InviteCodeManager inviteCodeManager;
    private final InviteCodeVerifier inviteCodeVerifier;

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

    public Family renameFamily(Long memberId, RenameFamily renameFamily) {
        Family family = familyReader.findForLeader(renameFamily.familyId(), memberId);
        Family renamed = familyManager.rename(family.getId(), renameFamily.name());

        log.info("[FamilyService] 가족 이름 변경 - familyId={}, memberId={}", family.getId(), memberId);

        return renamed;
    }

    /** 가족의 삭제와 초대 코드의 삭제를 함께 저장한다. */
    @Transactional
    public void deleteFamily(Long memberId, Long familyId) {
        Family family = familyReader.findForLeader(familyId, memberId);

        familyManager.delete(family.getId());
        inviteCodeManager.delete(family.getId());

        log.info("[FamilyService] 가족 삭제 - familyId={}, memberId={}", family.getId(), memberId);
    }

    public void removeMember(Long memberId, Long familyId, Long targetMemberId) {
        Family family = familyReader.findForLeader(familyId, memberId);

        familyManager.remove(family, targetMemberId);

        log.info(
            "[FamilyService] 구성원 내보내기 - familyId={}, memberId={}, targetMemberId={}",
            family.getId(),
            memberId,
            targetMemberId
        );
    }

    public List<Member> findBannedMembers(Long memberId, Long familyId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        List<Long> memberIds = familyReader.findBannedMemberIds(family.getId());

        return memberReader.findAll(memberIds);
    }

    public void unbanMember(Long memberId, Long familyId, Long targetMemberId) {
        Family family = familyReader.findForLeader(familyId, memberId);

        familyManager.unban(family.getId(), targetMemberId);

        log.info(
            "[FamilyService] 차단 해제 - familyId={}, memberId={}, targetMemberId={}",
            family.getId(),
            memberId,
            targetMemberId
        );
    }

    public List<Family> findRemovalNotices(Long memberId) {
        return familyReader.findWithRemovalNotice(memberId);
    }

    public void confirmRemovalNotice(Long memberId, Long familyId) {
        familyManager.confirmRemovalNotice(familyId, memberId);

        log.info("[FamilyService] 내보내짐 안내 확인 - familyId={}, memberId={}", familyId, memberId);
    }

    public InviteCode issueInviteCode(Long memberId, Long familyId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        InviteCode inviteCode = inviteCodeManager.issue(family.getId());

        log.info("[FamilyService] 초대 코드 발급 - familyId={}, memberId={}", family.getId(), memberId);

        return inviteCode;
    }

    public Optional<InviteCode> findInviteCode(Long memberId, Long familyId) {
        Family family = familyReader.findForLeader(familyId, memberId);

        return inviteCodeReader.findUsable(family.getId());
    }

    /** 코드를 확인한 것만으로는 참여하지 않는다. */
    public InvitedFamily findInvitedFamily(Long memberId, CheckInviteCode checkInviteCode) {
        InviteCode inviteCode = inviteCodeVerifier.verify(memberId, checkInviteCode.code());
        Family family = familyReader.find(inviteCode.getFamilyId());
        boolean joined = familyReader.existsMemberForInvite(family.getId(), memberId);

        return InvitedFamily.of(family, joined);
    }

    public Family joinFamily(Long memberId, JoinFamily joinFamily) {
        InviteCode inviteCode = inviteCodeVerifier.verifyForJoin(memberId, joinFamily.familyId(), joinFamily.code());
        Family family = familyReader.find(inviteCode.getFamilyId());

        familyManager.join(family.getId(), memberId);

        log.info("[FamilyService] 가족 참여 - familyId={}, memberId={}", family.getId(), memberId);

        return family;
    }

}
