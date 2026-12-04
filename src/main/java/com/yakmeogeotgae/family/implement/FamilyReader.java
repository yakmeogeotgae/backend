package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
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
        return familyRepository.findJoinedBy(memberId);
    }

    /**
     * 가족장이 관리할 가족을 찾는다(R-FAMILY-8). 가족이 없거나 삭제됐으면 리소스를 찾을 수 없다고 거절한다. 가족장이 아닌 구성원은 권한이 없다고 거절하고, 구성원이 아닌
     * 회원에게는 가족이 있는지를 숨긴다.
     */
    public Family findForLeader(Long familyId, Long memberId) {
        Family family = familyRepository.findByIdAndStatus(familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        if (family.isLeader(memberId)) {
            return family;
        }
        if (familyMemberRepository.existsByFamilyIdAndMemberIdAndStatus(familyId, memberId, EntityStatus.ACTIVE)) {
            throw new CustomException(ErrorCode.DEFAULT_FORBIDDEN);
        }
        throw new CustomException(ErrorCode.DEFAULT_NOT_FOUND);
    }

}
