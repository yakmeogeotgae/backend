package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.domain.Member;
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

    public List<Family> findJoinedBy(Long memberId) {
        return familyRepository.findJoinedBy(memberId, EntityStatus.ACTIVE);
    }

    /** 삭제한 가족도 찾는다. */
    public List<Family> findWithRemovalNotice(Long memberId) {
        return familyRepository.findByRemovalNotice(memberId, true);
    }

    public Family find(Long familyId) {
        return familyRepository.findByIdAndStatus(familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 같은 가족에서 겹친 요청이 차례로 처리되어 뒤의 요청이 앞의 결과를 보도록 행을 쓰기 잠금으로 읽는다. 트랜잭션 안에서 부른다. */
    public Family findInTurn(Long familyId) {
        return familyRepository.findForUpdateByIdAndStatus(familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    public boolean existsMember(Long familyId, Long memberId) {
        return familyMemberRepository.existsByFamilyIdAndMemberIdAndStatus(familyId, memberId, EntityStatus.ACTIVE);
    }

    public boolean existsMemberForInvite(Long familyId, Long memberId) {
        Optional<FamilyMember> familyMember = familyMemberRepository.findByFamilyIdAndMemberId(familyId, memberId);

        familyMember.ifPresent(FamilyMember::validateNotBanned);

        return familyMember.filter(FamilyMember::isActive)
            .isPresent();
    }

    public Family findAsMember(Long familyId, Long memberId) {
        Family family = familyRepository.findByIdAndMemberId(familyId, memberId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));

        return family;
    }

    public List<Member> findMembers(Long familyId) {
        List<Member> members = familyMemberRepository.findMembers(familyId, EntityStatus.ACTIVE);

        return members;
    }

    public List<Long> findMemberIds(Long familyId) {
        List<Long> memberIds = familyMemberRepository.findMemberIds(familyId, EntityStatus.ACTIVE);

        return memberIds;
    }

    public List<Member> findBannedMembers(Long familyId) {
        List<Member> members = familyMemberRepository.findMembersByBanned(familyId, true, EntityStatus.ACTIVE);

        return members;
    }

    /** 구성원이 아닌 회원에게는 가족이 있는지를 숨긴다. */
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
