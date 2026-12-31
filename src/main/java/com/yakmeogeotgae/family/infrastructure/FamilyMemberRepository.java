package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FamilyMemberRepository extends JpaRepository<FamilyMember, Long> {

    List<FamilyMember> findAllByFamilyIdAndStatus(Long familyId, EntityStatus status);

    List<FamilyMember> findAllByFamilyIdInAndStatus(List<Long> familyIds, EntityStatus status);

    /** 삭제 상태와 관계없이 찾는다. 내보낸 구성원의 기록은 삭제 상태로 남는다. */
    Optional<FamilyMember> findByFamilyIdAndMemberId(Long familyId, Long memberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<FamilyMember> findForUpdateByFamilyIdAndMemberIdAndStatus(
        Long familyId,
        Long memberId,
        EntityStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<FamilyMember> findForUpdateByFamilyIdAndMemberIdAndBanned(Long familyId, Long memberId, boolean banned);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<FamilyMember> findForUpdateByFamilyIdAndMemberIdAndRemovalNoticePending(
        Long familyId,
        Long memberId,
        boolean removalNoticePending
    );

    List<FamilyMember> findAllByMemberIdAndRemovalNoticePending(Long memberId, boolean removalNoticePending);

    long countByMemberIdAndStatus(Long memberId, EntityStatus status);

    boolean existsByFamilyId(Long familyId);

    @Query("""
        SELECT member FROM Member member
        JOIN FamilyMember familyMember ON familyMember.memberId = member.id
        WHERE familyMember.familyId = :familyId
          AND familyMember.status = :status
          AND member.status = :status
        """)
    List<Member> findMembers(Long familyId, EntityStatus status);

    @Query("""
        SELECT member.id FROM Member member
        JOIN FamilyMember familyMember ON familyMember.memberId = member.id
        WHERE familyMember.familyId = :familyId
          AND familyMember.status = :status
          AND member.status = :status
        """)
    List<Long> findMemberIds(Long familyId, EntityStatus status);

    /** 내보낸 구성원의 기록은 삭제 상태로 남아 회원의 상태만 본다. */
    @Query("""
        SELECT member FROM Member member
        JOIN FamilyMember familyMember ON familyMember.memberId = member.id
        WHERE familyMember.familyId = :familyId
          AND familyMember.banned = :banned
          AND member.status = :memberStatus
        """)
    List<Member> findMembersByBanned(Long familyId, boolean banned, EntityStatus memberStatus);

    @Modifying
    @Query("""
        DELETE FROM FamilyMember familyMember
        WHERE familyMember.familyId = :familyId
          AND familyMember.removalNoticePending = :removalNoticePending
        """)
    void deleteAllByFamilyIdAndRemovalNoticePending(Long familyId, boolean removalNoticePending);

}
