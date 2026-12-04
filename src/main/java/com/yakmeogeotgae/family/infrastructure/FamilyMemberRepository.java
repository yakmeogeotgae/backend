package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FamilyMemberRepository extends JpaRepository<FamilyMember, Long> {

    boolean existsByFamilyIdAndMemberIdAndStatus(Long familyId, Long memberId, EntityStatus status);

    List<FamilyMember> findAllByFamilyIdAndStatus(Long familyId, EntityStatus status);

    /** 삭제 상태와 관계없이 찾는다. 내보낸 구성원의 기록은 삭제 상태로 남는다. */
    Optional<FamilyMember> findByFamilyIdAndMemberId(Long familyId, Long memberId);

    Optional<FamilyMember> findByFamilyIdAndMemberIdAndStatus(Long familyId, Long memberId, EntityStatus status);

    List<FamilyMember> findAllByFamilyIdAndBanned(Long familyId, boolean banned);

    Optional<FamilyMember> findByFamilyIdAndMemberIdAndBanned(Long familyId, Long memberId, boolean banned);

    Optional<FamilyMember> findByFamilyIdAndMemberIdAndRemovalNoticePending(
        Long familyId,
        Long memberId,
        boolean removalNoticePending
    );

}
