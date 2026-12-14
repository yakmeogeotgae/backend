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

    /** 회원이 구성원으로 속한 가족을 찾는다. */
    public List<Family> findJoinedBy(Long memberId) {
        return familyRepository.findJoinedBy(memberId, EntityStatus.ACTIVE);
    }

    /** 회원이 확인하지 않은 내보내짐 안내가 있는 가족을 찾는다. 삭제한 가족도 찾는다(R-FAMILY-10). */
    public List<Family> findWithRemovalNotice(Long memberId) {
        return familyRepository.findByRemovalNotice(memberId, true);
    }

    /** 가족을 찾는다. 가족이 없거나 삭제됐으면 리소스를 찾을 수 없다고 거절한다. */
    public Family find(Long familyId) {
        return familyRepository.findByIdAndStatus(familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** ID의 가족을 찾는다. 순서는 보장하지 않는다. */
    public List<Family> findByIds(List<Long> familyIds) {
        return familyRepository.findAllByIdInAndStatus(familyIds, EntityStatus.ACTIVE);
    }

    /** 회원이 가족의 구성원인지 확인한다. */
    public boolean existsMember(Long familyId, Long memberId) {
        return familyMemberRepository.existsByFamilyIdAndMemberIdAndStatus(familyId, memberId, EntityStatus.ACTIVE);
    }

    /** 초대받은 회원이 이미 구성원인지 확인한다. 그 가족에서 차단된 회원은 거절한다(R-FAMILY-3). */
    public boolean existsMemberForInvite(Long familyId, Long memberId) {
        Optional<FamilyMember> familyMember = familyMemberRepository.findByFamilyIdAndMemberId(familyId, memberId);

        familyMember.ifPresent(FamilyMember::validateNotBanned);

        return familyMember.filter(FamilyMember::isActive)
            .isPresent();
    }

    /** 회원이 구성원인 가족을 찾는다. 가족이 없거나 삭제됐거나 회원이 구성원이 아니면 리소스를 찾을 수 없다고 거절한다. */
    public Family findAsMember(Long familyId, Long memberId) {
        if (!existsMember(familyId, memberId)) {
            throw new CustomException(ErrorCode.DEFAULT_NOT_FOUND);
        }

        return find(familyId);
    }

    /** 가족의 구성원인 회원의 ID를 찾는다. */
    public List<Long> findMemberIds(Long familyId) {
        return familyMemberRepository.findAllByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE)
            .stream()
            .map(FamilyMember::getMemberId)
            .toList();
    }

    /** 가족에서 차단된 회원의 ID를 찾는다. */
    public List<Long> findBannedMemberIds(Long familyId) {
        return familyMemberRepository.findAllByFamilyIdAndBanned(familyId, true)
            .stream()
            .map(FamilyMember::getMemberId)
            .toList();
    }

    /**
     * 가족장이 관리할 가족을 찾는다(R-FAMILY-8). 가족이 없거나 삭제됐으면 리소스를 찾을 수 없다고 거절한다. 가족장이 아닌 구성원은 권한이 없다고 거절하고, 구성원이 아닌
     * 회원에게는 가족이 있는지를 숨긴다.
     */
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
