package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class FamilyMemberManager {

    private final FamilyMemberRepository familyMemberRepository;
    private final FamilyReader familyReader;
    private final FamilyValidator familyValidator;

    @Transactional
    public Family join(Long familyId, Long memberId) {
        Family family = familyReader.find(familyId);
        Optional<FamilyMember> previous = familyMemberRepository.findByFamilyIdAndMemberId(familyId, memberId);

        if (previous.isPresent()) {
            previous.get().rejoin();
        } else {
            familyMemberRepository.save(FamilyMember.join(familyId, memberId));
        }

        return family;
    }

    @Transactional
    public void remove(Long familyId, Long memberId, Long targetMemberId) {
        Family family = familyReader.findByLeader(familyId, memberId);

        family.validateRemovable(targetMemberId);

        FamilyMember familyMember = familyMemberRepository
            .findByFamilyIdAndMemberIdAndStatus(familyId, targetMemberId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        familyMember.remove(LocalDateTime.now());
    }

    @Transactional
    public void unban(Long familyId, Long memberId, Long targetMemberId) {
        familyValidator.validateLeader(familyId, memberId);

        FamilyMember familyMember = familyMemberRepository
            .findByFamilyIdAndMemberIdAndBanned(familyId, targetMemberId, true)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        familyMember.unban();
    }

    @Transactional
    public void confirmRemovalNotice(Long familyId, Long memberId) {
        FamilyMember familyMember = familyMemberRepository
            .findByFamilyIdAndMemberIdAndRemovalNoticePending(familyId, memberId, true)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        familyMember.confirmRemovalNotice();
    }

}
