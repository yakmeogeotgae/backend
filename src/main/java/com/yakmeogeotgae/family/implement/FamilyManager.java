package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.domain.FamilyName;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class FamilyManager {

    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;

    /** 가족과 첫 구성원인 가족장을 함께 저장한다. */
    @Transactional
    public Family create(Long memberId, String name) {
        Family family = familyRepository.save(Family.create(new FamilyName(name), memberId));

        familyMemberRepository.save(FamilyMember.join(family.getId(), memberId));

        return family;
    }

    /** 회원을 가족의 구성원으로 받는다. 이미 구성원이면 그대로 둔다(R-FAMILY-2). */
    public void join(Long familyId, Long memberId) {
        if (familyMemberRepository.existsByFamilyIdAndMemberIdAndStatus(familyId, memberId, EntityStatus.ACTIVE)) {
            return;
        }

        familyMemberRepository.save(FamilyMember.join(familyId, memberId));
    }

}
