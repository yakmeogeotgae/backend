package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.domain.FamilyName;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class FamilyManager {

    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final FamilyReader familyReader;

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

    @Transactional
    public Family rename(Long familyId, String name) {
        Family family = familyReader.find(familyId);

        family.rename(new FamilyName(name));

        return family;
    }

    /** 가족과 구성원 기록을 삭제한다. 다른 구성원이 있으면 거절한다(R-FAMILY-7). */
    @Transactional
    public void delete(Long familyId) {
        Family family = familyReader.find(familyId);
        List<FamilyMember> members = familyMemberRepository.findAllByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE);

        family.delete(members, LocalDateTime.now());
    }

}
