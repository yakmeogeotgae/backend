package com.yakmeogeotgae.family.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.dto.command.JoinFamily;
import com.yakmeogeotgae.family.dto.result.FamilyWithMembers;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import com.yakmeogeotgae.family.implement.FamilyMemberReader;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.family.implement.InviteCodeVerifier;
import com.yakmeogeotgae.member.domain.Member;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class FamilyMemberService {

    private final FamilyReader familyReader;
    private final FamilyMemberReader familyMemberReader;
    private final FamilyMemberManager familyMemberManager;
    private final InviteCodeVerifier inviteCodeVerifier;

    public FamilyWithMembers findMembers(Long memberId, Long familyId) {
        return familyMemberReader.findWithMembers(familyId, memberId);
    }

    public Family joinFamily(Long memberId, JoinFamily joinFamily) {
        InviteCode inviteCode = inviteCodeVerifier.verifyByFamily(memberId, joinFamily.familyId(), joinFamily.code());
        Family family = familyMemberManager.join(inviteCode.getFamilyId(), memberId);

        log.info("[FamilyMemberService] 가족 참여 - familyId={}, memberId={}", family.getId(), memberId);

        return family;
    }

    public void removeMember(Long memberId, Long familyId, Long targetMemberId) {
        familyMemberManager.remove(familyId, memberId, targetMemberId);

        log.info(
            "[FamilyMemberService] 구성원 내보내기 - familyId={}, memberId={}, targetMemberId={}",
            familyId,
            memberId,
            targetMemberId
        );
    }

    public List<Member> findBannedMembers(Long memberId, Long familyId) {
        return familyMemberReader.findBannedMembers(familyId, memberId);
    }

    public void unbanMember(Long memberId, Long familyId, Long targetMemberId) {
        familyMemberManager.unban(familyId, memberId, targetMemberId);

        log.info(
            "[FamilyMemberService] 차단 해제 - familyId={}, memberId={}, targetMemberId={}",
            familyId,
            memberId,
            targetMemberId
        );
    }

    public List<Family> findRemovalNotices(Long memberId) {
        return familyReader.findWithRemovalNotice(memberId);
    }

    public void confirmRemovalNotice(Long memberId, Long familyId) {
        familyMemberManager.confirmRemovalNotice(familyId, memberId);

        log.info("[FamilyMemberService] 내보내짐 안내 확인 - familyId={}, memberId={}", familyId, memberId);
    }

}
