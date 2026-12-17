package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.dto.result.FamilyWithMembers;
import com.yakmeogeotgae.family.dto.result.InvitedFamily;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FamilyMemberReader {

    private final FamilyMemberRepository familyMemberRepository;
    private final FamilyReader familyReader;
    private final FamilyValidator familyValidator;

    public List<Member> findMembers(Long familyId) {
        return familyMemberRepository.findMembers(familyId, EntityStatus.ACTIVE);
    }

    public List<Long> findMemberIds(Long familyId) {
        return familyMemberRepository.findMemberIds(familyId, EntityStatus.ACTIVE);
    }

    public List<Member> findBannedMembers(Long familyId, Long memberId) {
        familyValidator.validateLeader(familyId, memberId);

        return familyMemberRepository.findMembersByBanned(familyId, true, EntityStatus.ACTIVE);
    }

    public FamilyWithMembers findWithMembers(Long familyId, Long memberId) {
        Family family = familyReader.findByMember(familyId, memberId);
        List<Member> members = findMembers(family.getId());

        return FamilyWithMembers.of(family, members);
    }

    public InvitedFamily findInvitedFamily(Long familyId, Long memberId) {
        Family family = familyReader.find(familyId);
        boolean joined = existsMemberForInvite(family.getId(), memberId);

        return InvitedFamily.of(family, joined);
    }

    private boolean existsMemberForInvite(Long familyId, Long memberId) {
        Optional<FamilyMember> familyMember = familyMemberRepository.findByFamilyIdAndMemberId(familyId, memberId);

        familyMember.ifPresent(FamilyMember::validateNotBanned);

        return familyMember.filter(FamilyMember::isActive)
            .isPresent();
    }

}
