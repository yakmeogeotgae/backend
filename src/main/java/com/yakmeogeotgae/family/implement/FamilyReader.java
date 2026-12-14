package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FamilyReader {

    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;

    public List<Family> findJoinedBy(Long memberId) {
        return familyRepository.findJoinedBy(memberId, EntityStatus.ACTIVE);
    }

    /** 삭제한 가족도 찾는다. */
    public List<Family> findWithRemovalNotice(Long memberId) {
        return familyRepository.findByRemovalNotice(memberId, true);
    }

    public Family find(Long familyId) {
        return familyRepository.findByIdAndStatus(familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    public boolean existsMember(Long familyId, Long memberId) {
        return familyMemberRepository.existsByFamilyIdAndMemberIdAndStatus(familyId, memberId, EntityStatus.ACTIVE);
    }

    public boolean existsMemberForInvite(Long familyId, Long memberId) {
        Optional<FamilyMember> familyMember = familyMemberRepository.findByFamilyIdAndMemberId(familyId, memberId);

        familyMember.ifPresent(FamilyMember::validateNotBanned);

        return familyMember.filter(FamilyMember::isActive)
            .isPresent();
    }

    public Family findAsMember(Long familyId, Long memberId) {
        if (!existsMember(familyId, memberId)) {
            throw new CustomException(ErrorCode.DEFAULT_NOT_FOUND);
        }

        return find(familyId);
    }

    public List<Long> findMemberIds(Long familyId) {
        return familyMemberRepository.findAllByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE)
            .stream()
            .map(FamilyMember::getMemberId)
            .toList();
    }

    public List<Long> findBannedMemberIds(Long familyId) {
        return familyMemberRepository.findAllByFamilyIdAndBanned(familyId, true)
            .stream()
            .map(FamilyMember::getMemberId)
            .toList();
    }

    /** 구성원이 아닌 회원에게는 가족이 있는지를 숨긴다. */
    public Family findForLeader(Long familyId, Long memberId) {
        Family family = find(familyId);

        if (family.isLeader(memberId)) {
            return family;
        }
        if (existsMember(familyId, memberId)) {
            throw new CustomException(ErrorCode.DEFAULT_FORBIDDEN);
        }
        throw new CustomException(ErrorCode.DEFAULT_NOT_FOUND);
    }

}
