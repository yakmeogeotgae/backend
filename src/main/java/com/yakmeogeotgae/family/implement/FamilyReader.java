package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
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

    /** 가족을 찾는다. 가족이 없거나 삭제됐으면 리소스를 찾을 수 없다고 거절한다. */
    public Family find(Long familyId) {
        return familyRepository.findByIdAndStatus(familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 회원이 가족의 구성원인지 확인한다. */
    public boolean existsMember(Long familyId, Long memberId) {
        return familyMemberRepository.existsByFamilyIdAndMemberIdAndStatus(familyId, memberId, EntityStatus.ACTIVE);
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
