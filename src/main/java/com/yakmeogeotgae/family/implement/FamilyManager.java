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
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class FamilyManager {

    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final FamilyReader familyReader;

    @Transactional
    public Family create(Long memberId, String name) {
        Family family = familyRepository.save(Family.create(new FamilyName(name), memberId));

        familyMemberRepository.save(FamilyMember.join(family.getId(), memberId));

        return family;
    }

    @Transactional
    public void join(Long familyId, Long memberId) {
        familyMemberRepository.findByFamilyIdAndMemberId(familyId, memberId)
            .ifPresentOrElse(
                FamilyMember::rejoin,
                () -> familyMemberRepository.save(FamilyMember.join(familyId, memberId))
            );
    }

    @Transactional
    public void remove(Family family, Long memberId) {
        family.validateRemovable(memberId);

        FamilyMember familyMember = familyMemberRepository
            .findByFamilyIdAndMemberIdAndStatus(family.getId(), memberId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        familyMember.remove(LocalDateTime.now());
    }

    @Transactional
    public void unban(Long familyId, Long memberId) {
        FamilyMember familyMember = familyMemberRepository
            .findByFamilyIdAndMemberIdAndBanned(familyId, memberId, true)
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

    @Transactional
    public Family rename(Long familyId, String name) {
        Family family = familyReader.find(familyId);

        family.rename(new FamilyName(name));

        return family;
    }

    /**
     * @param nextLeaderIds
     *            가족 ID별 다음 가족장의 회원 ID.
     */
    @Transactional
    public List<Long> leaveAll(Long memberId, Map<Long, Long> nextLeaderIds) {
        LocalDateTime now = LocalDateTime.now();
        List<Family> families = familyReader.findJoinedBy(memberId);
        List<Long> familyIds = families.stream()
            .map(Family::getId)
            .toList();
        Map<Long, List<FamilyMember>> members = familyMemberRepository
            .findAllByFamilyIdInAndStatus(familyIds, EntityStatus.ACTIVE)
            .stream()
            .collect(Collectors.groupingBy(FamilyMember::getFamilyId));

        // 가족을 읽은 뒤에 가족장이 가족을 삭제했으면 구성원이 없다.
        families.forEach(
            family -> family.leave(
                memberId,
                nextLeaderIds.get(family.getId()),
                members.getOrDefault(family.getId(), List.of()),
                now
            )
        );

        List<Long> deletedFamilyIds = families.stream()
            .filter(Family::isDeleted)
            .map(Family::getId)
            .toList();

        return deletedFamilyIds;
    }

    @Transactional
    public void delete(Long familyId) {
        Family family = familyReader.find(familyId);
        List<FamilyMember> members = familyMemberRepository.findAllByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE);

        family.delete(members, LocalDateTime.now());
    }

}
