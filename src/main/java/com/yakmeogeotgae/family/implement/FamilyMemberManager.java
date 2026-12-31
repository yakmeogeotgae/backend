package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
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
    private final FamilyEraser familyEraser;

    @Transactional
    public Family join(Long familyId, Long memberId) {
        Family family = familyReader.find(familyId);
        Optional<FamilyMember> previous = familyMemberRepository.findByFamilyIdAndMemberId(familyId, memberId);

        if (previous.filter(FamilyMember::isActive).isPresent()) {
            return family;
        }

        familyValidator.validateFamilyLimit(memberId);

        if (previous.isPresent()) {
            previous.get().rejoin();
        } else {
            familyMemberRepository.save(FamilyMember.join(familyId, memberId));
        }

        return family;
    }

    /** 그 회원의 탈퇴와 겹치면 탈퇴한 회원의 안내를 다시 남기지 않도록 구성원의 행을 쓰기 잠금으로 읽는다. */
    @Transactional
    public void remove(Long familyId, Long memberId, Long targetMemberId) {
        Family family = familyReader.findByLeader(familyId, memberId);

        family.validateRemovable(targetMemberId);

        FamilyMember familyMember = familyMemberRepository
            .findForUpdateByFamilyIdAndMemberIdAndStatus(familyId, targetMemberId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        familyMember.remove(LocalDateTime.now());
    }

    /** 그 회원의 탈퇴와 겹치면 없어진 안내를 되살리지 않도록 구성원의 행을 쓰기 잠금으로 읽는다. */
    @Transactional
    public void unban(Long familyId, Long memberId, Long targetMemberId) {
        familyValidator.validateLeader(familyId, memberId);

        FamilyMember familyMember = familyMemberRepository
            .findForUpdateByFamilyIdAndMemberIdAndBanned(familyId, targetMemberId, true)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        familyMember.unban();
    }

    /** 구성원의 행이 지워질 수 있어, 같은 안내의 확인이 겹치면 뒤의 요청이 앞의 결과를 보도록 행을 쓰기 잠금으로 읽는다. */
    @Transactional
    public void confirmRemovalNotice(Long familyId, Long memberId) {
        FamilyMember familyMember = familyMemberRepository
            .findForUpdateByFamilyIdAndMemberIdAndRemovalNoticePending(familyId, memberId, true)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        familyMember.confirmRemovalNotice();
        familyEraser.erase(familyId);
    }

    @Transactional
    public void confirmAllRemovalNotices(Long memberId) {
        List<FamilyMember> familyMembers = familyMemberRepository
            .findAllByMemberIdAndRemovalNoticePending(memberId, true);

        familyMembers.forEach(FamilyMember::confirmRemovalNotice);
        familyMembers.stream()
            .map(FamilyMember::getFamilyId)
            .forEach(familyEraser::erase);
    }

}
