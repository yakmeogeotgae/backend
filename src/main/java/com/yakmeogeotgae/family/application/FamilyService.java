package com.yakmeogeotgae.family.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.dto.command.CheckInviteCode;
import com.yakmeogeotgae.family.dto.command.JoinFamily;
import com.yakmeogeotgae.family.dto.command.NewFamily;
import com.yakmeogeotgae.family.dto.command.RenameFamily;
import com.yakmeogeotgae.family.dto.result.FamilyWithMembers;
import com.yakmeogeotgae.family.dto.result.InvitedFamily;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.family.implement.InviteCodeManager;
import com.yakmeogeotgae.family.implement.InviteCodeReader;
import com.yakmeogeotgae.family.implement.InviteCodeVerifier;
import com.yakmeogeotgae.member.domain.Member;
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
        Family family = familyReader.findByMember(familyId, memberId);
        List<Member> members = familyReader.findMembers(family.getId());

        return FamilyWithMembers.of(family, members);
    }

    public Family renameFamily(Long memberId, RenameFamily renameFamily) {
        Family family = familyManager.rename(renameFamily.familyId(), memberId, renameFamily.name());

        log.info("[FamilyService] 가족 이름 변경 - familyId={}, memberId={}", family.getId(), memberId);

        return family;
    }

    @Transactional
    public void deleteFamily(Long memberId, Long familyId) {
        familyManager.delete(familyId, memberId);
        inviteCodeManager.delete(familyId);

        log.info("[FamilyService] 가족 삭제 - familyId={}, memberId={}", familyId, memberId);
    }

    public void removeMember(Long memberId, Long familyId, Long targetMemberId) {
        familyManager.remove(familyId, memberId, targetMemberId);

        log.info(
            "[FamilyService] 구성원 내보내기 - familyId={}, memberId={}, targetMemberId={}",
            familyId,
            memberId,
            targetMemberId
        );
    }

    public List<Member> findBannedMembers(Long memberId, Long familyId) {
        return familyReader.findBannedMembers(familyId, memberId);
    }

    public void unbanMember(Long memberId, Long familyId, Long targetMemberId) {
        familyManager.unban(familyId, memberId, targetMemberId);

        log.info(
            "[FamilyService] 차단 해제 - familyId={}, memberId={}, targetMemberId={}",
            familyId,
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
        InviteCode inviteCode = inviteCodeManager.issue(familyId, memberId);

        log.info("[FamilyService] 초대 코드 발급 - familyId={}, memberId={}", familyId, memberId);

        return inviteCode;
    }

    public Optional<InviteCode> findInviteCode(Long memberId, Long familyId) {
        return inviteCodeReader.findUsable(familyId, memberId);
    }

    public InvitedFamily findInvitedFamily(Long memberId, CheckInviteCode checkInviteCode) {
        InviteCode inviteCode = inviteCodeVerifier.verify(memberId, checkInviteCode.code());
        Family family = familyReader.find(inviteCode.getFamilyId());
        boolean joined = familyReader.existsMemberForInvite(family.getId(), memberId);

        return InvitedFamily.of(family, joined);
    }

    public Family joinFamily(Long memberId, JoinFamily joinFamily) {
        InviteCode inviteCode = inviteCodeVerifier.verifyForJoin(memberId, joinFamily.familyId(), joinFamily.code());
        Family family = familyManager.join(inviteCode.getFamilyId(), memberId);

        log.info("[FamilyService] 가족 참여 - familyId={}, memberId={}", family.getId(), memberId);

        return family;
    }

}
