package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface FamilyRepository extends JpaRepository<Family, Long> {

    Optional<Family> findByIdAndStatus(Long id, EntityStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Family> findForUpdateByIdAndStatus(Long id, EntityStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Family> findForUpdateById(Long id);

    @Query("""
        SELECT family FROM Family family
        JOIN FamilyMember member ON member.familyId = family.id
        WHERE family.id = :id
          AND member.memberId = :memberId
          AND family.status = :status
          AND member.status = :status
        """)
    Optional<Family> findByIdAndMemberId(Long id, Long memberId, EntityStatus status);

    @Query("""
        SELECT family FROM Family family
        WHERE family.status = :status
          AND family.id IN (
              SELECT member.familyId FROM FamilyMember member
              WHERE member.memberId = :memberId
                AND member.status = :status
          )
        """)
    List<Family> findJoinedBy(Long memberId, EntityStatus status);

    @Query("""
        SELECT family FROM Family family
        WHERE family.id IN (
              SELECT member.familyId FROM FamilyMember member
              WHERE member.memberId = :memberId
                AND member.removalNoticePending = :removalNoticePending
          )
        """)
    List<Family> findByRemovalNotice(Long memberId, boolean removalNoticePending);

}
