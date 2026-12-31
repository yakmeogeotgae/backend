package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FamilyValidator {

    private static final int FAMILY_LIMIT = 5;

    private final FamilyReader familyReader;
    private final FamilyMemberRepository familyMemberRepository;

    public void validateMember(Long familyId, Long memberId) {
        familyReader.findByMember(familyId, memberId);
    }

    public void validateLeader(Long familyId, Long memberId) {
        familyReader.findByLeader(familyId, memberId);
    }

    public void validateFamilyLimit(Long memberId) {
        if (familyMemberRepository.countByMemberIdAndStatus(memberId, EntityStatus.ACTIVE) >= FAMILY_LIMIT) {
            throw new CustomException(ErrorCode.FAMILY_LIMIT_REACHED);
        }
    }

}
