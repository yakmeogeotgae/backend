package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.domain.FamilyName;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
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

    /** 회원을 가족의 구성원으로 받는다. 이미 구성원이면 그대로 두고, 내보냈던 기록은 되살린다(R-FAMILY-2). 차단된 회원은 거절한다(R-FAMILY-3). */
    @Transactional
    public void join(Long familyId, Long memberId) {
        familyMemberRepository.findByFamilyIdAndMemberId(familyId, memberId)
            .ifPresentOrElse(
                FamilyMember::rejoin,
                () -> familyMemberRepository.save(FamilyMember.join(familyId, memberId))
            );
    }

    /** 가족에서 구성원을 내보낸다. 가족장이면 충돌로, 구성원이 아닌 회원이면 리소스를 찾을 수 없다고 거절한다. */
    @Transactional
    public void remove(Family family, Long memberId) {
        family.validateRemovable(memberId);

        FamilyMember familyMember = familyMemberRepository
            .findByFamilyIdAndMemberIdAndStatus(family.getId(), memberId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        familyMember.remove(LocalDateTime.now());
    }

    /** 가족에서 차단된 회원의 차단을 푼다. 차단되지 않은 회원이면 리소스를 찾을 수 없다고 거절한다. */
    @Transactional
    public void unban(Long familyId, Long memberId) {
        FamilyMember familyMember = familyMemberRepository
            .findByFamilyIdAndMemberIdAndBanned(familyId, memberId, true)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        familyMember.unban();
    }

    /** 회원이 확인한 내보내짐 안내를 없앤다. 그 가족의 안내가 없으면 리소스를 찾을 수 없다고 거절한다. */
    @Transactional
    public void confirmRemovalNotice(Long familyId, Long memberId) {
        FamilyMember familyMember = familyMemberRepository
            .findByFamilyIdAndMemberIdAndRemovalNoticePending(familyId, memberId, true)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        familyMember.confirmRemovalNotice();
    }

    @Transactional
    public Family rename(Long familyId, String name) {
        Family family = familyReader.find(familyId);

        family.rename(new FamilyName(name));

        return family;
    }

    /**
     * 탈퇴하는 회원을 속한 모든 가족에서 뺀다. 한 가족이 거절하면 어느 가족도 바뀌지 않는다. 삭제한 가족의 ID를 돌려준다.
     *
     * @param nextLeaderIds
     *            가족 ID별 다음 가족장의 회원 ID.
     */
    @Transactional
    public List<Long> leaveAll(Long memberId, Map<Long, Long> nextLeaderIds) {
        LocalDateTime now = LocalDateTime.now();
        List<Family> families = familyReader.findJoinedBy(memberId);

        families.forEach(
            family -> family.leave(
                memberId,
                nextLeaderIds.get(family.getId()),
                familyMemberRepository.findAllByFamilyIdAndStatus(family.getId(), EntityStatus.ACTIVE),
                now
            )
        );

        return families.stream()
            .filter(Family::isDeleted)
            .map(Family::getId)
            .toList();
    }

    /** 가족과 구성원 기록을 삭제한다. 다른 구성원이 있으면 거절한다(R-FAMILY-7). */
    @Transactional
    public void delete(Long familyId) {
        Family family = familyReader.find(familyId);
        List<FamilyMember> members = familyMemberRepository.findAllByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE);

        family.delete(members, LocalDateTime.now());
    }

}
